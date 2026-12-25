package com.github.irybov.web.controller;

import static org.hamcrest.CoreMatchers.containsString;
import static org.hamcrest.CoreMatchers.is;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.BufferedWriter;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.io.Writer;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.zip.GZIPOutputStream;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCrypt;
import org.springframework.security.task.DelegatingSecurityContextAsyncTaskExecutor;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.irybov.database.entity.Account;
import com.github.irybov.database.entity.Bill;
import com.github.irybov.database.entity.Operation;
import com.github.irybov.service.dto.AccountResponse;
import com.github.irybov.service.dto.BillResponse;
import com.github.irybov.service.dto.OperationResponse;
import com.github.irybov.service.mapper.AccountMapper;
import com.github.irybov.service.mapper.AccountMapperImpl;
import com.github.irybov.service.mapper.BillMapper;
import com.github.irybov.service.mapper.BillMapperImpl;
import com.github.irybov.service.mapper.CycleAvoidingMappingContext;
import com.github.irybov.service.mapper.OperationMapper;
import com.github.irybov.service.mapper.OperationMapperImpl;
import com.github.irybov.service.service.AccountService;
import com.github.irybov.service.service.BillService;
import com.github.irybov.service.service.OperationService;
import com.github.irybov.web.config.CaffeineConfig;
import com.github.irybov.web.config.SecurityBeans;
import com.github.irybov.web.config.SecurityConfig;
import com.github.irybov.web.security.JWTUtility;
import com.opencsv.CSVWriter;

import jakarta.persistence.EntityNotFoundException;
import jakarta.persistence.PersistenceException;

@WithMockUser(username = "0000000000", roles = "ADMIN")
@WebMvcTest(AdminController.class)
@Import(value = {SecurityConfig.class, SecurityBeans.class, CaffeineConfig.class, 
		OperationMapperImpl.class,  BillMapperImpl.class, AccountMapperImpl.class})
class AdminControllerTest {

	@MockitoBean
	@Qualifier("accountServiceAlias")
	private AccountService accountService;
	@MockitoBean
	@Qualifier("billServiceAlias")
	private BillService billService;
	@MockitoBean
	@Qualifier("operationServiceAlias")
	private OperationService operationService;
	@MockitoBean
	private UserDetailsService accountDetailsService;	
	@MockitoBean
	private JWTUtility jwtUtility;
	@Autowired
	private MockMvc mockMVC;
	@Autowired
	private ObjectMapper mapper;
	
	private Authentication authentication() {
		return SecurityContextHolder.getContext().getAuthentication();
	}
	private String phone;
	
	private static Account entity;
	
	@MockitoSpyBean
	private OperationMapper mapStruct;
	@MockitoSpyBean
	private AccountMapper accountMapper;
	@MockitoSpyBean
	private BillMapper billMapper;
	
	@TestConfiguration
	static class ExecutorConfig {
	
		@Bean
	    @Primary
	    public Executor asyncExecutor() {
	    	final int cores = Runtime.getRuntime().availableProcessors();
	    	final ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
	    	executor.setCorePoolSize(cores);
	        executor.setMaxPoolSize(cores * 2);
	        executor.setQueueCapacity(cores * 4);
	    	executor.initialize();
	    	return new DelegatingSecurityContextAsyncTaskExecutor(executor);
	    }
		
	}

	@BeforeAll
	static void prepare() {
		
		entity = new Account
				("Admin", "Adminov", "0000000000", "adminov@greenmail.io", LocalDate.of(2001, 01, 01), "superadmin", true);
		entity.setCreatedAt(OffsetDateTime.now());
		entity.setUpdatedAt(OffsetDateTime.now());
		entity.setId(0);
	}
	
	@BeforeEach
	void set_up() {
		phone = authentication().getName();		
	}
	
	@Test
	void can_get_clients_list() throws Exception {
		
		List<AccountResponse> clients = new ArrayList<>();
		Account entity = new Account("Admin", "Adminov", "0000000000", "adminov@greenmail.io", LocalDate.of(2001, 01, 01),
				 BCrypt.hashpw("superadmin", BCrypt.gensalt(4)), true);
		clients.add(accountMapper.toDTO(entity, new CycleAvoidingMappingContext()));
		when(accountService.getAll()).thenReturn(clients);
		
		byte[] output = data_2_gzip_converter(clients);
		
		MvcResult result = mockMVC.perform(get("/accounts"))
			.andExpect(request().asyncStarted())
			.andReturn();
			
		mockMVC.perform(asyncDispatch(result))
			.andExpect(status().isOk())
			.andExpect(content().contentType(MediaType.APPLICATION_OCTET_STREAM_VALUE))
			.andExpect(content().bytes(output));
		
	    verify(accountService).getAll();
	}
	private byte[] data_2_gzip_converter(List<AccountResponse> clients) throws IOException {
		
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
	
	@Test
	void clients_empty_or_null_returns_ok() throws Exception {
		when(accountService.getAll()).thenReturn(new ArrayList<AccountResponse>());
		
		MvcResult result = mockMVC.perform(get("/accounts"))
			.andExpect(request().asyncStarted())
			.andReturn();
			
		mockMVC.perform(asyncDispatch(result))
			.andExpect(status().isOk());
		
		
		when(accountService.getAll()).thenReturn(null);
		
		result = mockMVC.perform(get("/accounts"))
			.andExpect(request().asyncStarted())
			.andReturn();
			
		mockMVC.perform(asyncDispatch(result))
			.andExpect(status().isOk());
		
		
	    verify(accountService, times(2)).getAll();
	}
	
	@Test
	void can_change_account_status() throws Exception {
		
		when(accountService.changeStatus(anyInt())).thenReturn(false);		
		
		mockMVC.perform(patch("/accounts/{id}/status", "0"))
			.andExpect(status().isOk())
			.andExpect(content().string(containsString("false")));
		
	    verify(accountService).changeStatus(anyInt());
	}
	
	@Test
	void returns_conflict_when_account_is_locked() throws Exception {
		
	    when(accountService.changeStatus(anyInt()))
	            .thenThrow(new CannotAcquireLockException("Lock timeout"));

	    mockMVC.perform(patch("/accounts/{id}/status", "0"))
	            .andExpect(status().isConflict())
	            .andExpect(header().string("Retry-After", "1"))
	            .andExpect(content().string(containsString("locked")));
	    
	    verify(accountService).changeStatus(anyInt());
	}
	
	@Test
	void can_change_bill_status() throws Exception {
		
		when(billService.changeStatus(anyInt())).thenReturn(false);
		
		mockMVC.perform(patch("/bills/{id}/status", "0"))
			.andExpect(status().isOk())
			.andExpect(content().string(containsString("false")));
		
	    verify(billService).changeStatus(anyInt());
	}
	
	@Test
	void returns_conflict_when_bill_is_locked() throws Exception {
		
	    when(billService.changeStatus(anyInt()))
	            .thenThrow(new CannotAcquireLockException("Lock timeout"));

	    mockMVC.perform(patch("/bills/{id}/status", "0"))
	            .andExpect(status().isConflict())
	            .andExpect(header().string("Retry-After", "1"))
	            .andExpect(content().string(containsString("locked")));
	    
	    verify(billService).changeStatus(anyInt());
	}
	
	@Test
	void input_mismatch_exception() throws Exception {
		
/*		assertThatThrownBy(() -> mockMVC.perform(get("/accounts/search/{phone}", "XXL"))
				.andExpect(status().isInternalServerError()))
				.hasCause(new InputMismatchException("Phone number should be of 10 digits"));*/
		
		mockMVC.perform(get("/accounts/{phone}/search", "XXL"))
			.andExpect(status().isBadRequest())
//			.andExpect(jsonPath("$.report").value("Phone number should be of 10 digits"));
			.andExpect(content().string(containsString("Phone number should be of 10 digits")));
	}
	
	@Test
	void account_not_found_exception() throws Exception {
		
		String wrong = "9999999999";
//		when(accountService.getAccountDTO(wrong))
		when(accountService.getFullDTO(wrong))
			.thenThrow(new PersistenceException("Account with phone " + wrong + " not found"));
		
		mockMVC.perform(get("/accounts/{phone}/search", wrong))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.report").value("Account with phone " + wrong + " not found"));
		
//	    verify(accountService).getAccountDTO(wrong);
	    verify(accountService).getFullDTO(wrong);
	}
	
	@Test
	void can_get_account_info() throws Exception {
		
		AccountResponse account = accountMapper.toDTO(entity, new CycleAvoidingMappingContext());
		List<BillResponse> bills = new ArrayList<>();
		Bill bill = new Bill("SEA", true, entity);
//		bill.setOwner(entity);
		bills.add(billMapper.toDTO(bill, new CycleAvoidingMappingContext()));
		account.setBills(bills);
//		when(accountService.getAccountDTO(phone)).thenReturn(account);
		when(accountService.getFullDTO(phone)).thenReturn(account);
//		when(accountService.getBills(anyInt())).thenReturn(bills);
		
		mockMVC.perform(get("/accounts/{phone}/search", phone))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.id").isNumber())
			.andExpect(jsonPath("$.createdAt").isNotEmpty())
			.andExpect(jsonPath("$.updatedAt").isNotEmpty())
			.andExpect(jsonPath("$.active").isBoolean())
			.andExpect(jsonPath("$.name").value("Admin"))
			.andExpect(jsonPath("$.surname").value("Adminov"))
			.andExpect(jsonPath("$.phone").value(phone))
			.andExpect(jsonPath("$.birthday").isNotEmpty())
			.andExpect(jsonPath("$.bills").isArray())
			.andExpect(jsonPath("$.bills.length()", is(1)));
		
//	    verify(accountService).getAccountDTO(phone);
//	    verify(accountService).getBills(anyInt());
	    verify(accountService).getFullDTO(phone);
	}
	
	@Test
	void can_get_operations_page() throws Exception {
		
		List<OperationResponse> operations = new ArrayList<>();
		operations.add(mapStruct.toDTO(new Operation()));
//		OperationPage page = new OperationPage();
//		Pageable pageable = PageRequest.of(page.getPageNumber(), page.getPageSize(),
//										   page.getSortDirection(), page.getSortBy());
		Page<OperationResponse> operationPage = new PageImpl<>(operations);
		
		when(operationService.getPage(
				anyInt(),
				nullable(String.class),
				nullable(Double.class),
				nullable(Double.class),
				nullable(OffsetDateTime.class),
				nullable(OffsetDateTime.class),
				any(Pageable.class)))
				.thenReturn(operationPage);
		
		mockMVC.perform(get("/operations/{id}/pageable", "0")
//						.param("action", "unknown")
//						.param("minval", "0.01")
//						.param("maxval", "0.02")
//						.param("mindate", "1900-01-01")
//						.param("maxdate", "2020-01-01")
//						.param("sort", "amount,asc")
//						.param("sort", "id,desc")
//						.param("page", "0")
//						.param("size", "0")
				)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.pageable").exists())
			.andExpect(jsonPath("$.sort").exists())
			.andExpect(jsonPath("$.content").isArray())
			.andExpect(jsonPath("$.content").isNotEmpty());
		
		verify(operationService).getPage(
				anyInt(),
				nullable(String.class),
				nullable(Double.class),
				nullable(Double.class),
				nullable(OffsetDateTime.class),
				nullable(OffsetDateTime.class),
				any(Pageable.class));
	}
	
	@Test
	void can_export_data_2_csv_file() throws Exception {
		
		List<OperationResponse> operations = new ArrayList<>();
		Operation operation = Operation.builder()
				.amount(0.00)
				.action("infernal")
				.currency("SEA")
				.recipient(0)
				.createdAt(OffsetDateTime.now())
				.bank("Demo")
				.build();
		operations.add(mapStruct.toDTO(operation));

		Bill fake = new Bill("SEA", true, entity);
		fake.setBalance(BigDecimal.valueOf(9.99));
		fake.setCreatedAt(OffsetDateTime.now());
		BillResponse bill = billMapper.toDTO(fake, new CycleAvoidingMappingContext());
		
		CompletableFuture<List<OperationResponse>> futureOperations =
				CompletableFuture.completedFuture(operations);
		when(operationService.getAll(anyInt())).thenReturn(futureOperations.join());
		CompletableFuture<BillResponse> futureBill = CompletableFuture.completedFuture(bill);
		when(billService.getBillDTO(anyInt())).thenReturn(futureBill.join());

//		CompletableFuture<byte[]> futureByteArray = CompletableFuture.completedFuture
//				(data_2_csv_converter(futureBill.join(), futureOperations.join()));
		
		MvcResult result = mockMVC.perform(get("/operations/{id}/print", "0"))
			.andExpect(request().asyncStarted())
			.andReturn();
		
		mockMVC.perform(asyncDispatch(result))
			.andExpect(status().isCreated())
			.andExpect(content().contentType(MediaType.APPLICATION_OCTET_STREAM_VALUE))
			.andExpect(content().bytes(data_2_csv_converter(futureBill.join(), futureOperations.join())));
		
		verify(operationService).getAll(anyInt());
		verify(billService).getBillDTO(anyInt());
	}	
	private byte[] data_2_csv_converter(BillResponse bill, List<OperationResponse> operations) throws IOException {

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
	
	@Test
	void data_on_fetch_exception() throws Exception {
		
		List<OperationResponse> operations = new ArrayList<>();
		
		CompletableFuture<List<OperationResponse>> futureOperations =
				CompletableFuture.completedFuture(operations);
		when(operationService.getAll(anyInt())).thenReturn(futureOperations.join());
		when(billService.getBillDTO(anyInt())).thenThrow(new EntityNotFoundException());
//		CompletableFuture<BillResponse> futureBill = CompletableFuture.completedFuture(null);
		
		MvcResult result = mockMVC.perform(get("/operations/{id}/print", "0"))
			.andExpect(request().asyncStarted())
			.andReturn();
			
		mockMVC.perform(asyncDispatch(result))
			.andExpect(status().isInternalServerError())
			.andExpect(content().bytes(new byte[0]));
			
		verify(operationService).getAll(anyInt());
		verify(billService).getBillDTO(anyInt());
	}
	
	@AfterEach
	void tear_down() {
		phone = null;
	}
	
	@AfterAll
	static void clear() {
		entity = null;
	}
	
}
