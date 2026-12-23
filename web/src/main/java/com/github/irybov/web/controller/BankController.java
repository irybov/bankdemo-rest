package com.github.irybov.web.controller;

import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.FileSystems;
import java.util.Currency;
import java.util.HashSet;
import java.util.Map;
import java.util.Scanner;
import java.util.Set;
import java.util.concurrent.Executor;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.github.irybov.service.dto.AccountResponse;
import com.github.irybov.service.dto.BillRequest;
import com.github.irybov.service.dto.BillResponse;
import com.github.irybov.service.dto.OperationRequest;
import com.github.irybov.service.dto.PasswordRequest;
import com.github.irybov.service.exception.RegistrationException;
import com.github.irybov.service.service.AccountService;
import com.github.irybov.service.service.BillService;
import com.github.irybov.service.service.OperationService;
import com.github.irybov.web.exception.PrivacyException;
import com.github.irybov.web.misc.Action;
import com.github.irybov.web.misc.EmitterPayload;
import com.github.irybov.web.misc.SseNotificationRegistry;

import io.swagger.v3.oas.annotations.Hidden;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.PostConstruct;
import jakarta.persistence.EntityNotFoundException;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;

@Tag(name = "Controller for client's actions")
@Slf4j
//@Validated
@Controller
public class BankController extends BaseController {

	@Autowired
	@Qualifier("accountServiceAlias")
	private AccountService accountService;
	@Autowired
	@Qualifier("billServiceAlias")
	private BillService billService;
	@Autowired
	@Qualifier("operationServiceAlias")
	private OperationService operationService;
	
	@Autowired
	private RestClient restClient;
	
	private final Executor executorService;
	private final SseNotificationRegistry registry;
	public BankController(Executor executorService, SseNotificationRegistry registry) {
		this.executorService = executorService;
		this.registry = registry;
	}
	
	@Value("${external.payment-service}")
	private String externalURL;
	
	private Set<Currency> currencies = new HashSet<>();
	@PostConstruct
	private void init() {
		
		final String SLASH = FileSystems.getDefault().getSeparator();
		final String PATH = System.getProperty("user.dir") + SLASH + "files";
		File dir = new File(PATH);
		if(!dir.exists()) {new File(PATH).mkdir();}		
		File file = new File(PATH + SLASH + "currencies.txt");
		
		try(Scanner scanner = new Scanner(new FileReader(file))) {
			while(scanner.hasNextLine()) {
				String line = scanner.nextLine();
				line.trim();
				if(line.length() == 3) {
					Currency currency = Currency.getInstance(line.toUpperCase());
					currencies.add(currency);
				}
				else if(line.length() == 0) break;					
				else throw new UncheckedIOException(
						new IOException("Wrong data format inside currencies.txt file"));
			}
		}
		catch (IOException exc) {
			log.error(exc.getMessage(), exc);
			throw new UncheckedIOException(exc);
		}
	}
	
	@Operation(description = "Returns client's private information")
	@ApiResponses(value = 
		{@ApiResponse(responseCode = "200", content = @Content(schema = @Schema(implementation = AccountResponse.class))), 
		 @ApiResponse(responseCode = "403", description = "Security restricted information", content = @Content(mediaType = "text/plain"))})
	@PreAuthorize("hasRole('CLIENT')")
	@GetMapping(value = "/accounts/{phone}", produces = MediaType.APPLICATION_JSON_VALUE)
	@ResponseBody
	public AccountResponse getClientInfo(@PathVariable String phone, HttpServletResponse response) {

		String current = authentication().getName();
		if(!current.equals(phone)) {
			log.warn("User {} tries to get protected information about {}", current, phone);
			throw new PrivacyException("Security restricted information");
		}
		
		AccountResponse account = accountService.getFullDTO(phone);
		log.info("User {} has enter own private area", account.getPhone());
		return account;
	}
	
	@Operation(description = "Creates a new bill in database")
	@ApiResponses(value = 
		{@ApiResponse(responseCode = "201", content = @Content(schema = @Schema(implementation = BillResponse.class))), 
		 @ApiResponse(responseCode = "400", description = "Wrong currency provided", content = @Content(mediaType = "text/plain"))})
	@PreAuthorize("hasRole('CLIENT')")
	@PostMapping(value = "/bills", produces = MediaType.APPLICATION_JSON_VALUE)
	@ResponseBody
	public BillResponse createBill(@Valid @RequestBody BillRequest billRequest, HttpServletResponse response) {

		String currency = billRequest.getCurrency().toUpperCase();
		if(currencies.contains(Currency.getInstance(currency))) {
			log.info("Client {} creates new {} bill", billRequest.getPhone(), currency);
	//		if(params.get("currency").isEmpty()) return "Please choose currency type";
	//		if(params.get("phone").isEmpty()) phone = authentication().getName();		
			BillResponse billResponse = accountService.addBill(billRequest);
			response.setStatus(HttpServletResponse.SC_CREATED);
			return billResponse;
		}
		else {
			response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
			throw new RegistrationException("Wrong currency provided");
		}
	}
	
	@Operation(description = "Deletes the existing bill from database")
	@PreAuthorize("hasRole('CLIENT')")
	@DeleteMapping("/bills/{id}")
	@ResponseBody
	public void deleteBill(@PathVariable int id) {
		log.info("Client {} deletes bill with id {}", authentication().getName(), id);
		billService.deleteBill(id);
	}
	
	@Operation(description = "Checks recipient's name and surename")
	@ApiResponses(value = 
		{@ApiResponse(responseCode = "200", content = @Content(mediaType = "text/plain")), 
		 @ApiResponse(responseCode = "404", content = @Content(mediaType = "text/plain"))})
	@PreAuthorize("hasRole('CLIENT')")
	@GetMapping("/bills/{id}")
	@ResponseBody
	public String checkOwner(@PathVariable int id, HttpServletResponse response) {
		
		BillResponse bill = null;
		try {
			bill = billService.getBillDTO(id);
		}
		catch (EntityNotFoundException exc) {
			log.error(exc.getMessage(), exc);
			response.setStatus(HttpServletResponse.SC_NOT_FOUND);
			return exc.getMessage();
		}		
		return bill.getOwner().getName() + " " + bill.getOwner().getSurname();
	}
	
	@Operation(description = "Operates money by specified action's type")
	@ApiResponses(value = 
		{@ApiResponse(responseCode = "200", content = @Content(mediaType = "text/plain")), 
		 @ApiResponse(responseCode = "400", content = @Content(mediaType = "text/plain")), 
		 @ApiResponse(responseCode = "404", content = @Content(mediaType = "text/plain")), 
		 @ApiResponse(responseCode = "503", content = @Content(mediaType = "text/plain"))})
	@PreAuthorize("hasRole('CLIENT')")
	@PatchMapping("/bills/{id}")
	public ResponseEntity<String> operateMoney(@PathVariable int id, 
			@RequestParam(required=false) String recipient,
			@RequestParam Map<String, String> params) {
		
		String phone = authentication().getName();
		int target = -1;
		if(recipient != null) {
			target = Integer.parseInt(recipient);
			if(params.get("action").equals("transfer")) {
				try {
					billService.getBillDTO(target);
				}
				catch (EntityNotFoundException exc) {
					log.error(exc.getMessage(), exc);
/*					modelMap.addAttribute("id", id);
					modelMap.addAttribute("action", params.get("action"));
					modelMap.addAttribute("balance", params.get("balance"));
					modelMap.addAttribute("message", exc.getMessage());*/
//					response.setStatus(HttpServletResponse.SC_NOT_FOUND);
//					return "bill/transfer";
					return new ResponseEntity<String>(exc.getMessage(), HttpStatus.NOT_FOUND);
				}
			}
		}
		log.info("User {} performs {} operation with bill {}", phone, params.get("action"), id);
		
		final String currency = billService.getBillDTO(id).getCurrency();
		final Action action = Action.valueOf(params.get("action").toUpperCase());
		com.github.irybov.database.entity.Operation operation;
		switch(action) {		
		case DEPOSIT -> {
//			try {
				operation = operationService.deposit
				(Double.valueOf(params.get("amount")), params.get("action"), currency, id, "Demo");
				billService.deposit(operation);
				log.info("{} has been added to bill {}", params.get("amount"), id);}
//			}
//			catch (PaymentException exc) {
/*				log.warn(exc.getMessage(), exc);
				modelMap.addAttribute("id", id);
				modelMap.addAttribute("action", params.get("action"));
				modelMap.addAttribute("balance", params.get("balance"));
				modelMap.addAttribute("message", exc.getMessage());
				response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
				return "bill/payment";*/
//			}
			
		case WITHDRAW -> {
//			try {
				operation = operationService.withdraw
				(Double.valueOf(params.get("amount")), params.get("action"), currency, id, "Demo");
				billService.withdraw(operation);
				log.info("{} has been taken from bill {}", params.get("amount"), id);}
//			}
//			catch (PaymentException exc) {
/*				log.warn(exc.getMessage(), exc);
				modelMap.addAttribute("id", id);
				modelMap.addAttribute("action", params.get("action"));
				modelMap.addAttribute("balance", params.get("balance"));
				modelMap.addAttribute("message", exc.getMessage());
				response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
				return "bill/payment";*/
//			}
			
		case TRANSFER -> {
//			try {
				operation = operationService.transfer
				(Double.valueOf(params.get("amount")), params.get("action"), currency, id, target, 
						"Demo");
				billService.transfer(operation);
				log.info("{} has been sent from {} to bill ", params.get("amount"), id, target);

				executorService.execute(() -> {
					activateEmitter(operation.getRecipient(), operation.getAmount());
				});}
//			}
//			catch (PaymentException exc) {
/*				log.warn(exc.getMessage(), exc);
				modelMap.addAttribute("id", id);
				modelMap.addAttribute("action", params.get("action"));
				modelMap.addAttribute("balance", params.get("balance"));
				modelMap.addAttribute("message", exc.getMessage());
				response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
				return "bill/transfer";*/
//			}
			
		case EXTERNAL -> {
			OperationRequest request = new OperationRequest(id, target, currency, 
					Double.valueOf(params.get("amount")), params.get("bank"));
			String json = null;
			try {
				json = mapper.writeValueAsString(request);
			}
			catch (JsonProcessingException exc) {
				log.warn(exc.getMessage(), exc);
			}
			
			try {
//				RestTemplate restTemplate = new RestTemplate();
				ResponseEntity<String> result = restClient
				.post() 
				.uri("/verify") 
				.body(json) 
				.retrieve() 
				.toEntity(String.class);
				
				if(result.getStatusCode().value() == 200) {
//					try {
						operation = operationService.transfer
						(Double.valueOf(params.get("amount")), params.get("action"), currency, id, 
								target, params.get("bank"));
						billService.outward(operation);
						log.info("{} has been sent to bill {} in bank {}", params.get("amount"), 
								target, params.get("bank"));
//						redirectAttributes.addFlashAttribute("message", result.getBody());
//					}
//					catch (PaymentException exc) {
/*						log.warn(exc.getMessage(), exc);
						modelMap.addAttribute("id", id);
						modelMap.addAttribute("action", params.get("action"));
						modelMap.addAttribute("balance", params.get("balance"));
						modelMap.addAttribute("message", exc.getMessage());
						response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
						return "bill/external";*/
//					}
				}
				else {
					log.warn(result.getBody());
/*					modelMap.addAttribute("id", id);
					modelMap.addAttribute("action", params.get("action"));
					modelMap.addAttribute("balance", params.get("balance"));
					modelMap.addAttribute("message", result.getBody());*/
//					response.setStatus(result.getStatusCodeValue());
//					return "bill/external";
					return new ResponseEntity<String>(result.getBody(), 
							HttpStatus.valueOf(result.getStatusCode().value()));
				}
			}
/*			catch(HttpClientErrorException | HttpServerErrorException | 
					UnknownHttpStatusCodeException exc) {
				log.warn(exc.getResponseBodyAsString());
				modelMap.addAttribute("id", id);
				modelMap.addAttribute("action", params.get("action"));
				modelMap.addAttribute("balance", params.get("balance"));
				modelMap.addAttribute("message", exc.getResponseBodyAsString());
				response.setStatus(exc.getRawStatusCode());
				return "bill/external";
			}*/
			catch(ResourceAccessException exc) {
				log.error(exc.getMessage());
/*				modelMap.addAttribute("id", id);
				modelMap.addAttribute("action", params.get("action"));
				modelMap.addAttribute("balance", params.get("balance"));
				modelMap.addAttribute("message", "Service is temporary unavailable");*/
//				response.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
//				return "bill/external";
				return new ResponseEntity<String>(exc.getMessage(), HttpStatus.SERVICE_UNAVAILABLE);
			}}
		}
//		return "redirect:/accounts/show/" + phone;
		return ResponseEntity.ok().body("Done!");
	}
	
	@Operation(description = "Recieves incoming payment from external system")
	@ApiResponses(value = 
		{@ApiResponse(responseCode = "200", description = "Successfully received", content = @Content(mediaType = "text/plain")), 
		 @ApiResponse(responseCode = "400", content = @Content(array = @ArraySchema(schema = @Schema(implementation = String.class)))),
		 @ApiResponse(responseCode = "500", content = @Content(mediaType = "text/plain"))})
	@CrossOrigin(originPatterns = "${external.payment-service}", methods = {RequestMethod.OPTIONS, RequestMethod.POST})
	@RequestMapping(path = "/bills/external",
					consumes = {MediaType.APPLICATION_JSON_VALUE, MediaType.APPLICATION_XML_VALUE},
					produces = {MediaType.APPLICATION_JSON_VALUE, MediaType.APPLICATION_XML_VALUE})
	public ResponseEntity<String> receiveMoney(@Valid @RequestBody OperationRequest dto) {	
		
/*		ValidatorFactory factory = Validation.buildDefaultValidatorFactory();
		Validator validator = factory.getValidator();
		Set<ConstraintViolation<OperationRequest>> violations = validator.validate(dto);		
		if(!violations.isEmpty()) {
			List<String> messages = new ArrayList<>();
			for (ConstraintViolation<OperationRequest> violation : violations) {
				messages.add(violation.getMessage());
			}			
			return new ResponseEntity<List<String>>(messages, HttpStatus.BAD_REQUEST);
		}*/
		
//		try {
	com.github.irybov.database.entity.Operation operation = operationService.transfer
			(dto.getAmount(), Action.EXTERNAL.name().toLowerCase(), dto.getCurrency(), 
					dto.getSender(), dto.getRecipient(), dto.getBank());
			billService.external(operation);
			log.info("{} has been recieved to bill {}", operation.getAmount(), operation.getRecipient());
/*		}
		catch (PaymentException exc) {
			log.warn(exc.getMessage(), exc);
			return ResponseEntity.internalServerError().body(exc.getMessage());
		}
*/		
		executorService.execute(() -> {
			activateEmitter(dto.getRecipient(), dto.getAmount());
		});

		return ResponseEntity.ok().body("Successfully received");
	}
	
	@Hidden
	@PreAuthorize("hasRole('CLIENT')")
	@GetMapping(path = "/bills/notify", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
	public SseEmitter registerEmitter() {return registry.register(authentication().getName());}
    private void activateEmitter(int id, double amount) {
        try {
            BillResponse bill = billService.getBillDTO(id);
            String phone = bill.getOwner().getPhone();
            String payload = mapper.writeValueAsString(new EmitterPayload(id, amount));
            registry.send(phone, payload);
        }
        catch (Exception exc) {
            log.warn(exc.getMessage(), exc);
        }
    }
	
	@Operation(description = "Submits password's change")
	@ApiResponses(value = 
		{@ApiResponse(responseCode = "200", description = "Password changed", content = @Content(mediaType = "text/plain")), 
		 @ApiResponse(responseCode = "400", content = @Content(array = @ArraySchema(schema = @Schema(implementation = String.class)))),
		 @ApiResponse(responseCode = "409", description = "Current password mismatch", content = @Content(mediaType = "text/plain"))})
	@PreAuthorize("hasRole('CLIENT') or hasRole('ADMIN')")
	@PatchMapping("/accounts/{phone}")
	@ResponseBody
	public String submitPassword(@PathVariable String phone, 
			@Valid @RequestBody PasswordRequest passwordRequest, HttpServletResponse response) {
		
		if(!accountService.comparePassword(passwordRequest.getOldPassword(), phone)) {
			log.warn("User {} fails to confirm current password", authentication().getName());
			response.setStatus(HttpServletResponse.SC_CONFLICT);
			return "Current password mismatch";
		}
		accountService.changePassword(phone, passwordRequest.getNewPassword());
			
		log.info("User {} changes password to a new one", authentication().getName());
		return "Password changed";
	}
	
}
