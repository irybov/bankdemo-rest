package com.github.irybov.web.controller;

import java.io.BufferedInputStream;
import java.io.BufferedWriter;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.io.UncheckedIOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.zip.GZIPOutputStream;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.io.InputStreamResource;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.data.web.SortDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.github.irybov.service.dto.AccountResponse;
import com.github.irybov.service.dto.BillResponse;
import com.github.irybov.service.dto.OperationResponse;
import com.github.irybov.service.service.AccountService;
import com.github.irybov.service.service.BillService;
import com.github.irybov.service.service.OperationService;
import com.github.irybov.web.misc.PageableAPI;
import com.github.irybov.web.misc.RestPage;
import com.opencsv.CSVWriter;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.persistence.EntityNotFoundException;
import jakarta.persistence.PersistenceException;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.constraints.Pattern;
import lombok.extern.slf4j.Slf4j;

@Tag(name = "Controller for admin's actions ")
@Slf4j
@Validated
@Controller
@PreAuthorize("hasRole('ADMIN')")
public class AdminController extends BaseController {

	@Autowired
	@Qualifier("accountServiceAlias")
	private AccountService accountService;
	@Autowired
	@Qualifier("billServiceAlias")
	private BillService billService;
	@Autowired
	@Qualifier("operationServiceAlias")
	private OperationService operationService;
	
	private final Executor executorService;
	public AdminController(@Qualifier("asyncExecutor") Executor executorService) {
		this.executorService = executorService;
	}
	
	@Operation(description = "Returns information about client")
	@ApiResponses(value = 
		{@ApiResponse(responseCode = "200", content = @Content(mediaType = "text/plain")), 
		 @ApiResponse(responseCode = "400", content = @Content(mediaType = "text/plain")),
		 @ApiResponse(responseCode = "404", content = @Content(mediaType = "text/plain"))})
	@Parameter(description = "Phone number should be of 10 digits", required = true, 
		schema = @Schema(type = "integer", format = "^\\d{10}$"))
	@GetMapping("/accounts/{phone}/search")
	public ResponseEntity<?> searchAccount(
			@Parameter(description = "10-digit account phone number", example = "1234567890")
			@Pattern(regexp = "^\\d{10}$", message = "Phone number should be of 10 digits")
			@PathVariable String phone) {
		
		AccountResponse target = null;
		try {
			target = accountService.getFullDTO(phone);
			log.info("Admin {} requests data about client {}", authentication().getName(), phone);
			return new ResponseEntity<AccountResponse>(target, HttpStatus.OK);
		}
		catch (PersistenceException exc) {
			log.error("Database exception: account with phone {} not found", phone, exc);
			
			Map<String, String> map = Stream.of(new String[][] {{"report", exc.getMessage()},})
							.collect(Collectors.toMap(data -> data[0], data -> data[1]));
			String json = null;
			try {json = mapper.writeValueAsString(map);}
			catch (JsonProcessingException jpe) {log.error(jpe.getMessage(), jpe);}
			return new ResponseEntity<String>(json, HttpStatus.NOT_FOUND);
		}
	}

	@Operation(description = "Returns list of all clients")
	@GetMapping(value = "/accounts", produces = MediaType.APPLICATION_OCTET_STREAM_VALUE)
	public CompletableFuture<ResponseEntity<byte[]>> getClientsList(){
		
	    return CompletableFuture.supplyAsync(() -> {
	        List<AccountResponse> clients = accountService.getAll();
	        if (clients == null) {clients = Collections.emptyList();}
	        try {
	            byte[] bytes = dataToGzipConverter(clients);
	            return ResponseEntity.ok()
	                    .header(HttpHeaders.CONTENT_ENCODING, "gzip")
	                    .body(bytes);
	        }
	        catch (IOException exc) {throw new UncheckedIOException("Error while compressing clients list", exc);}
	    }, executorService)
	    .exceptionally(exc -> {
	        log.error("Failed to fetch clients list: {}", exc.getMessage(), exc);
	        return ResponseEntity.internalServerError().build();
	    });
	}
	
	private byte[] dataToGzipConverter(List<AccountResponse> clients) throws IOException {
		
		String json = mapper.writeValueAsString(clients);
		byte[] data = json.getBytes(StandardCharsets.UTF_8);
		
		ByteArrayOutputStream baos = new ByteArrayOutputStream();
		try(OutputStream gzip = new GZIPOutputStream(baos);){
			gzip.write(data);
			gzip.flush();
		}
		
		byte[] bytes = baos.toByteArray();
		try {baos.flush();}
		finally {baos.close();}
		return bytes;
	}
	
	@Operation(description = "Changes client status")
	@PatchMapping("/accounts/{id}/status")
	@ResponseBody
	public String changeAccountStatus(@PathVariable int id) {		
		Boolean status = null;
		status = accountService.changeStatus(id);
		log.info("Admin {} changes active status of client {} to {}", authentication().getName(), id, status);
		return status.toString();
	}
	
	@Operation(description = "Changes bill status")
	@PatchMapping("/bills/{id}/status")
	@ResponseBody
	public String changeBillStatus(@PathVariable int id) {
		Boolean status = null;
		status = billService.changeStatus(id);
		log.info("Admin {} changes active status of bill {} to {}", authentication().getName(), id, status);
		return status.toString();
	}
	
	@Operation(description = "Returns filtered pageable list of bill's operations")
	@PageableAPI
	@GetMapping("/operations/{id}/pageable")
	@ResponseBody
	public Page<OperationResponse> getOperationsPage(
			@PathVariable int id,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate mindate, 
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate maxdate,
			@RequestParam(required = false) Double minval, 
			@RequestParam(required = false) Double maxval, 
			@RequestParam(required = false) String action, 
			@SortDefault(sort = "id", direction = Sort.Direction.DESC) @PageableDefault Pageable pageable) {
		
		OffsetDateTime dateFrom = mindate != null ? OffsetDateTime.of(mindate, LocalTime.MIN, ZoneOffset.UTC) : null;
		OffsetDateTime dateTo = maxdate != null ? OffsetDateTime.of(maxdate, LocalTime.MAX, ZoneOffset.UTC) : null;
		
		log.info("Admin {} requests list of operations with bill {}", authentication().getName(), id);
		
		return operationService.getPage(id, action, minval, maxval, dateFrom, dateTo, pageable);
	}
	
	@Operation(description = "Exports bill's operations list to CSV file")
	@GetMapping(value = "/operations/{id}/print", produces = MediaType.APPLICATION_OCTET_STREAM_VALUE)
	@ResponseBody
	public CompletableFuture<InputStreamResource> export2csv(@PathVariable int id, HttpServletResponse response) {

		CompletableFuture<List<OperationResponse>> futureOperations =
				CompletableFuture.supplyAsync(() -> operationService.getAll(id), executorService);
		CompletableFuture<BillResponse> futureBill = CompletableFuture.supplyAsync
				(() -> {try {return billService.getBillDTO(id);}
					   	catch(EntityNotFoundException exc) {
					   		log.error(exc.getMessage(), exc);
					   		return null;
					   	}
					}, executorService);
		
		return CompletableFuture.supplyAsync
				(() -> {
					try {
						byte[] data = dataToCsvConverter(futureBill.join(), futureOperations.join());
						response.setStatus(HttpServletResponse.SC_CREATED);
						log.info("Admin {} exports data about bill {} to csv", authentication().getName(), id);
						return data;
					}
					catch (Exception exc) {
						log.error(exc.getMessage(), exc);
						response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
						return new byte[0];
					}
				}, executorService)
				.thenApply(data -> new InputStreamResource(new BufferedInputStream(
						new ByteArrayInputStream(data))));
	}
	private byte[] dataToCsvConverter(BillResponse bill, List<OperationResponse> operations) throws Exception {

	    AccountResponse account = bill.getOwner();

	    List<String[]> data = new ArrayList<>();
	    data.add(new String[]{account.getName(), account.getSurname(), account.getPhone()});
	    data.add(new String[0]);

	    data.add(new String[]{bill.getCurrency(), String.valueOf(bill.getBalance()), bill.getCreatedAt().toString()});
	    data.add(new String[0]);

	    data.add(new String[]{"Action", "Amount", "When", "Recipient", "Sender", "Bank"});

	    for (OperationResponse operation : operations) {
	        data.add(new String[]{
	                operation.getAction(),
	                String.valueOf(operation.getAmount()),
	                operation.getCreatedAt().toString(),
	                String.valueOf(operation.getRecipient()),
	                String.valueOf(operation.getSender()),
	                operation.getBank()
	        });
	    }

	    try (ByteArrayOutputStream baos = new ByteArrayOutputStream();
	         Writer osw = new OutputStreamWriter(baos, StandardCharsets.UTF_8);
	         Writer bw = new BufferedWriter(osw);
	         CSVWriter writer = new CSVWriter(bw)) {
	        writer.writeAll(data);
	        writer.flush();
	        return baos.toByteArray();
	    }
	}
	
}
