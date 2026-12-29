package com.github.irybov.web;


import static org.assertj.core.api.AssertionsForClassTypes.assertThat;
import static org.hamcrest.CoreMatchers.containsString;
import static org.hamcrest.CoreMatchers.equalTo;
import static org.hamcrest.CoreMatchers.hasItem;
import static org.hamcrest.CoreMatchers.is;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import javax.sql.DataSource;

import org.assertj.core.api.Assertions;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.TestInstance.Lifecycle;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.context.ApplicationContext;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.core.io.ClassPathResource;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.test.context.support.WithAnonymousUser;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.util.UriComponentsBuilder;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.xml.XmlMapper;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.irybov.database.dao.AccountDAO;
import com.github.irybov.database.entity.Account;
import com.github.irybov.database.jpa.AccountJPA;
import com.github.irybov.service.domain.ActiveImpl;
import com.github.irybov.service.domain.ImplMode;
import com.github.irybov.service.dto.AccountRequest;
import com.github.irybov.service.dto.AccountResponse;
import com.github.irybov.service.dto.BillRequest;
import com.github.irybov.service.dto.BillResponse;
import com.github.irybov.service.dto.LoginRequest;
import com.github.irybov.service.dto.OperationRequest;
import com.github.irybov.service.dto.OperationResponse;
import com.github.irybov.service.dto.PasswordRequest;
import com.github.irybov.service.exception.RegistrationException;
import com.github.irybov.service.security.AccountDetails;
import com.github.irybov.service.security.AccountDetailsService;
import com.github.irybov.service.service.AccountService;
import com.github.irybov.service.service.BillService;
import com.github.irybov.service.service.OperationService;
import com.github.irybov.web.misc.SseNotificationRegistry;
import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.client.WireMock;
import com.github.tomakehurst.wiremock.core.WireMockConfiguration;
import com.icegreen.greenmail.configuration.GreenMailConfiguration;
import com.icegreen.greenmail.junit5.GreenMailExtension;
import com.icegreen.greenmail.util.GreenMailUtil;
import com.icegreen.greenmail.util.ServerSetupTest;
import com.zaxxer.hikari.HikariDataSource;

import jakarta.mail.internet.MimeMessage;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.servlet.http.HttpServletResponse;
import wiremock.org.eclipse.jetty.http.HttpStatus;

@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@Transactional
@Testcontainers
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
public class BankDemoBootApplicationIT {
	
    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:18.6-alpine")
//    	.withReuse(true)
    	.withUsername("postgres")
    	.withPassword("2309");
    
    @DynamicPropertySource
    static void registerPgProperties(DynamicPropertyRegistry registry) {
    	registry.add("spring.datasource.driver-class-name", postgres::getDriverClassName);
    	registry.add("spring.liquibase.driver-class-name", postgres::getDriverClassName);
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.liquibase.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.liquibase.user", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("spring.liquibase.password", postgres::getPassword);
    }

	@Autowired
	private MockMvc mockMVC;

	@Autowired
	private ObjectMapper mapper;
	
	@MockitoSpyBean
	@Qualifier("accountServiceAlias")
	private AccountService accountService;
	
	@MockitoSpyBean
	@Qualifier("billServiceAlias")
	private BillService billService;

	private static WireMockServer wireMockServer;
	
	@BeforeAll
	static void prepare() {
        wireMockServer = new WireMockServer(
                WireMockConfiguration.options()
                    .bindAddress("localhost")
                    .port(4567)
            );
		wireMockServer.start();
	}
	@BeforeEach
	void setup() {wireMockServer.resetAll();}
	
	private Authentication authentication() {return SecurityContextHolder.getContext().getAuthentication();}

	@Test
	void context_loading(ApplicationContext context) {
		assertThat(context).isNotNull();
		assertThat(postgres.isRunning()).isTrue();
	}
	
    @Nested
    class ActuatorAccessIT{
    	
		@Test
		void actuator_allowed() throws Exception {
	        mockMVC.perform(get("/actuator/").with(httpBasic("remote", "remote")))
	    		.andExpect(status().isOk());
		}
		
		@Test
		void actuator_denied() throws Exception {
	        mockMVC.perform(get("/actuator/"))
	    		.andExpect(status().isUnauthorized());
		}
		
		@Test
		void actuator_forbidden() throws Exception {
	        mockMVC.perform(get("/actuator/").with(httpBasic("3333333333", "gingerchick")))
	    		.andExpect(status().isForbidden());
		}
		
	}	
	
	
    @Nested
    class SwaggerAccessIT{
    	
		private static final String ADMIN_PHONE = "3333333333";
		private static final String CLIENT_PHONE = "1111111111";
    	
		@Test
		void swagger_allowed() throws Exception {
		    mockMVC.perform(get("/dox").with(httpBasic(ADMIN_PHONE, "gingerchick")))
	            .andExpect(status().is3xxRedirection())
	            .andExpect(redirectedUrl("/swagger-ui/index.html"));

		    mockMVC.perform(get("/dox/swagger-ui/index.html").with(httpBasic(ADMIN_PHONE, "gingerchick")))
		        .andExpect(status().isOk())
		        .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_HTML));
		}
		
		@Test
		void swagger_denied() throws Exception {
	        mockMVC.perform(get("/dox").with(httpBasic(CLIENT_PHONE, "supervixen")))
				.andExpect(status().isForbidden());
			
	        mockMVC.perform(get("/dox/swagger-ui/index.html").with(httpBasic(CLIENT_PHONE, "supervixen")))
				.andExpect(status().isForbidden());
		}

	    @Disabled
	    @Test
	    void can_get_swagger_html() throws Exception {
	        mockMVC.perform(get("/dox/swagger-ui/index.html"))
	        	.andExpect(status().isOk())
	        	.andExpect(content().contentType(MediaType.TEXT_HTML));
	    }
		
	    @Test
	    void can_get_api_docs() throws Exception {
	        mockMVC.perform(get("/dox/v3/api-docs").with(httpBasic(ADMIN_PHONE, "gingerchick")))
				.andExpect(status().isOk())
				.andExpect(content().contentType(MediaType.APPLICATION_JSON));		
		}

	    @Test
	    void denied_api_docs() throws Exception {
	        mockMVC.perform(get("/dox/v3/api-docs").with(httpBasic(CLIENT_PHONE, "supervixen")))
				.andExpect(status().isForbidden());		
		}
	    
	    @Disabled
	    @Test
	    void can_get_swagger_config() throws Exception {
	        mockMVC.perform(get("/dox/v3/api-docs/swagger-config"))
				.andExpect(status().isOk())
				.andExpect(content().contentType(MediaType.APPLICATION_JSON));		
		}
		
    }
    
    @TestInstance(TestInstance.Lifecycle.PER_CLASS)
	@Nested
	class AuthControllerIT{
    	
	    @Autowired
	    private AccountJPA jpa;
	    @Autowired
	    private AccountDAO dao;
		@PersistenceContext
		private EntityManager entityManager;
	    @Autowired
	    ApplicationContext context;
	    @Autowired
	    @Qualifier("pendingAccountsCache")
	    private Cache<String, AccountRequest> pendingAccountsCache;
	    @Autowired
	    @Qualifier("otpCache")
		private Cache<String, LoginRequest> otpCache;
	    @Autowired
	    private AccountDetailsService accountDetailsService;
	    
		@Value("${server.address}")
		private String uri;
		@Value("${server.port}")
		private int port;
		@Value("${server.servlet.context-path}")
		private String path;
		@Value("${external.payment-service}")
		private String externalURL;
	    
		@RegisterExtension
		GreenMailExtension greenMail = new GreenMailExtension(ServerSetupTest.SMTP)
		        .withConfiguration(GreenMailConfiguration.aConfig().withUser("irybov", "bankdemo"))
		        .withPerMethodLifecycle(false);
    	
		private static final String PHONE = "0000000000";
		
		private String mailbox = "@greenmail.io";
		private AccountRequest buildCorrectAccountRequest() {
			AccountRequest accountRequest = new AccountRequest();
			accountRequest.setBirthday(LocalDate.of(1989, 01, 30));
			accountRequest.setName("Kylie");
			accountRequest.setPassword("blackmamba");
			accountRequest.setPhone("4444444444");
			accountRequest.setSurname("Bunbury");
			accountRequest.setEmail(accountRequest.getSurname().toLowerCase() + mailbox);
			return accountRequest;
		}
		
		@Autowired
		private ActiveImpl activeImpl;
		@Autowired
		private TransactionTemplate txTemplate;
		
	    @BeforeEach
	    void clearCaches() {
	        pendingAccountsCache.invalidateAll();
	        otpCache.invalidateAll();
	    }
	    
	    @Test
	    @Transactional(propagation = Propagation.NOT_SUPPORTED)
	    void concurrent_activation_different_links_same_user() throws Exception {
	        ImplMode previousMode = activeImpl.get();

	        try {
	            activeImpl.set(ImplMode.JPA);
	            runConcurrentDifferentLinksCheck();

	            activeImpl.set(ImplMode.DAO);
	            runConcurrentDifferentLinksCheck();
	        }
	        finally {
	            activeImpl.set(previousMode);
	        }
	    }

	    private void runConcurrentDifferentLinksCheck() throws Exception {
	        AccountRequest req1 = buildCorrectAccountRequest();
	        AccountRequest req2 = buildCorrectAccountRequest();
	        req2.setPhone(req1.getPhone());
	        req2.setEmail(req1.getEmail());

	        try {
				mockMVC.perform(post("/register")
						.contentType(MediaType.APPLICATION_JSON)
						.content(mapper.writeValueAsString(req1)))
					.andExpect(status().isOk())
					.andExpect(content().string("Check your email"));

				mockMVC.perform(post("/register")
						.contentType(MediaType.APPLICATION_JSON)
						.content(mapper.writeValueAsString(req2)))
					.andExpect(status().isOk())
					.andExpect(content().string("Check your email"));

	            List<String> tails = new ArrayList<>(pendingAccountsCache.asMap().keySet());
	            assertEquals(2, tails.size());

	            int threads = 2;
	            ExecutorService pool = Executors.newFixedThreadPool(threads);
	            CountDownLatch ready = new CountDownLatch(threads);
	            CountDownLatch start = new CountDownLatch(1);
	            List<Future<Integer>> futures = new ArrayList<>();

	            for (String tail : tails) {
	                futures.add(pool.submit(() -> {
	                    ready.countDown();
	                    start.await();
	                    return mockMVC.perform(get("/activate/{tail}", tail)
	                            .header(HttpHeaders.ORIGIN, externalURL))
	                        .andReturn()
	                        .getResponse()
	                        .getStatus();
	                }));
	            }

	            ready.await(5, TimeUnit.SECONDS);
	            start.countDown();

	            List<Integer> statuses = new ArrayList<>();
	            for (Future<Integer> future : futures) {
	                statuses.add(future.get(10, TimeUnit.SECONDS));
	            }
	            pool.shutdown();

	            assertEquals(2, statuses.size());
	            assertTrue(statuses.containsAll(List.of(
	                HttpServletResponse.SC_CREATED,
	                HttpServletResponse.SC_CONFLICT
	            )));
	            assertTrue(pendingAccountsCache.asMap().isEmpty());
//	            assertTrue(jpa.findByPhone(req1.getPhone()).isPresent());
	            assertTrue(dao.getAccount(req1.getPhone()) != null);
	        }
	        finally {
	            pendingAccountsCache.invalidateAll();
	            txTemplate.executeWithoutResult(status -> {
//	                jpa.findByPhone(req1.getPhone()).ifPresent(jpa::delete)
		            Account account = dao.getAccount(req1.getPhone());
		            if (account != null) {dao.deleteAccount(account);}
	            });
	        }
	    }

	    @Test
	    @Transactional(propagation = Propagation.NOT_SUPPORTED)
	    void concurrent_double_click_same_activation_link() throws Exception {
	        ImplMode previousMode = activeImpl.get();

	        try {
	            activeImpl.set(ImplMode.JPA);
	            runConcurrentDoubleClickCheck();

	            activeImpl.set(ImplMode.DAO);
	            runConcurrentDoubleClickCheck();
	        }
	        finally {
	            activeImpl.set(previousMode);
	        }
	    }

	    private void runConcurrentDoubleClickCheck() throws Exception {
	        AccountRequest req = buildCorrectAccountRequest();

	        try {
				mockMVC.perform(post("/register")
						.contentType(MediaType.APPLICATION_JSON)
						.content(mapper.writeValueAsString(req)))
					.andExpect(status().isOk())
					.andExpect(content().string("Check your email"));

	            String tail = pendingAccountsCache.asMap().keySet().iterator().next();

	            int threads = 2;
	            ExecutorService pool = Executors.newFixedThreadPool(threads);
	            CountDownLatch ready = new CountDownLatch(threads);
	            CountDownLatch start = new CountDownLatch(1);
	            List<Future<Integer>> futures = new ArrayList<>();

	            for (int i = 0; i < threads; i++) {
	                futures.add(pool.submit(() -> {
	                    ready.countDown();
	                    start.await();
	                    return mockMVC.perform(get("/activate/{tail}", tail)
	                            .header(HttpHeaders.ORIGIN, externalURL))
	                        .andReturn()
	                        .getResponse()
	                        .getStatus();
	                }));
	            }

	            ready.await(5, TimeUnit.SECONDS);
	            start.countDown();

	            List<Integer> statuses = new ArrayList<>();
	            for (Future<Integer> future : futures) {
	                statuses.add(future.get(10, TimeUnit.SECONDS));
	            }
	            pool.shutdown();

	            assertEquals(2, statuses.size());
	            assertTrue(statuses.containsAll(List.of(
	                HttpServletResponse.SC_CREATED,
	                HttpServletResponse.SC_GONE
	            )));
//	            assertTrue(jpa.findByPhone(req.getPhone()).isPresent());
	            assertTrue(dao.getAccount(req.getPhone()) != null);
	        }
	        finally {
	            pendingAccountsCache.invalidateAll();
	            txTemplate.executeWithoutResult(status -> {
//	                jpa.findByPhone(req.getPhone()).ifPresent(jpa::delete)
		            Account account = dao.getAccount(req.getPhone());
		            if (account != null) {dao.deleteAccount(account);}
	            });
	        }
	    }
		
		@Test
		void accepted_registration() throws Exception {
			
			greenMail.purgeEmailFromAllMailboxes();
			
			AccountRequest accountRequest = buildCorrectAccountRequest();			
			mockMVC.perform(post("/register")
					.contentType(MediaType.APPLICATION_JSON)
					.content(mapper.writeValueAsString(accountRequest)))
				.andExpect(status().isOk())
				.andExpect(content().string("Check your email"));
			
			Awaitility.await().untilAsserted(() -> {
				assertEquals(true, greenMail.isRunning());
				MimeMessage receivedMessage = greenMail.getReceivedMessages()[0];
				assertEquals(1, receivedMessage.getAllRecipients().length);
				assertEquals(accountRequest.getSurname().toLowerCase() + mailbox, receivedMessage.getAllRecipients()[0].toString());
				assertEquals("noreply@bankdemo.com", receivedMessage.getFrom()[0].toString());
				assertEquals("Confirm your registration", receivedMessage.getSubject());
				assertFalse(GreenMailUtil.getBody(receivedMessage).isEmpty());
				assertTrue(GreenMailUtil.getBody(receivedMessage)
						.startsWith("<a href='http://" + uri + ":" + port + path + "/activate/"));
				assertTrue(GreenMailUtil.getBody(receivedMessage)
						.endsWith("' target=\"_blank\">Activate your account</a>"));
				assertFalse(GreenMailUtil.getBody(receivedMessage).contains("Shit happens"));
			});
		}
		
		@Test
		void rejected_registration() throws Exception {
			
			AccountRequest accountRequest = new AccountRequest();
			accountRequest.setBirthday(null);
			accountRequest.setName("i");
			accountRequest.setPassword("superb");
			accountRequest.setPhone("xxx");
			accountRequest.setSurname("a");
						
			mockMVC.perform(post("/register")
					.contentType(MediaType.APPLICATION_JSON)
					.content(mapper.writeValueAsString(accountRequest)))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$", hasItem("Please select your date of birth")))
				.andExpect(jsonPath("$.length()", equalTo(8)))
				.andExpect(jsonPath("$").isArray());

			accountRequest.setBirthday(LocalDate.now().plusYears(10L));			
			mockMVC.perform(post("/register")
					.contentType(MediaType.APPLICATION_JSON)
					.content(mapper.writeValueAsString(accountRequest)))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$", hasItem("Birthday can't be future time")))
				.andExpect(jsonPath("$.length()", equalTo(8)))
				.andExpect(jsonPath("$").isArray());
			
			accountRequest = buildCorrectAccountRequest();
//			accountRequestDTO.setBirthday("2001-01-01");
			accountRequest.setBirthday(LocalDate.now().minusYears(10L));
			accountRequest.setPhone("0000000000");
			
			mockMVC.perform(post("/register")
					.contentType(MediaType.APPLICATION_JSON)
					.content(mapper.writeValueAsString(accountRequest)))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$", hasItem("You must be 18+ to register")))
				.andExpect(jsonPath("$", hasItem("This number is already in use")))
				.andExpect(jsonPath("$.length()", equalTo(2)))
				.andExpect(jsonPath("$").isArray());
		}

		@Test
		void successful_activation() throws Exception {
			
//			ReflectionTestUtils.setField(context.getBean(AuthController.class), "pendingAccountsCache", pendingAccountsCache);
			
			AccountRequest accountRequest = buildCorrectAccountRequest();
			mockMVC.perform(post("/register")
					.contentType(MediaType.APPLICATION_JSON)
					.content(mapper.writeValueAsString(accountRequest)))
				.andExpect(status().isOk())
				.andExpect(content().string("Check your email"));
			
			List<String> keys = new ArrayList<>(pendingAccountsCache.asMap().keySet());
			String tail = keys.get(0);
			
			mockMVC.perform(get("/activate/{tail}", tail).header(HttpHeaders.ORIGIN, externalURL))
				.andExpect(status().isCreated())
				.andExpect(content().string("Your account has been created"));
		}
		
		@Test
		void failed_activation() throws Exception {
			
//			ReflectionTestUtils.setField(context.getBean(AuthController.class), "accounts", pendingAccountsCache);
			
			AccountRequest accountRequest = buildCorrectAccountRequest();
			mockMVC.perform(post("/register")
					.contentType(MediaType.APPLICATION_JSON)
					.content(mapper.writeValueAsString(accountRequest)))
				.andExpect(status().isOk())
				.andExpect(content().string("Check your email"));
			
			List<String> keys = new ArrayList<>(pendingAccountsCache.asMap().keySet());
			String tail = keys.get(0);
			accountRequest = pendingAccountsCache.asMap().get(tail);
			accountRequest.setPhone(PHONE);
			
			pendingAccountsCache.put(tail, accountRequest);
			mockMVC.perform(get("/activate/{tail}", tail).header(HttpHeaders.ORIGIN, externalURL))
				.andExpect(status().isConflict());
//				.andExpect(content().string("This number is already in use"));
				// .andExpect(content().contentTypeCompatibleWith(new MediaType(MediaType.TEXT_PLAIN)));
			
			mockMVC.perform(get("/activate/{tail}", tail).header(HttpHeaders.ORIGIN, externalURL))
				.andExpect(status().isGone())
				.andExpect(content().string("Link has been expired, try to register again"));
		}
		
		@Test
		void violated_activation() throws Exception {
			
			String tail = "tail";
			mockMVC.perform(get("/activate/{tail}", tail).header(HttpHeaders.ORIGIN, externalURL))
				.andExpect(status().isBadRequest())
				.andExpect(content().string(containsString("Path variable should be 8 chars length")));
			
			tail = " ";
			mockMVC.perform(get("/activate/{tail}", tail).header(HttpHeaders.ORIGIN, externalURL))
				.andExpect(status().isBadRequest())
				.andExpect(content().string(containsString("Path variable must not be blank")));
			
			tail = "";
			mockMVC.perform(get("/activate/{tail}", tail).header(HttpHeaders.ORIGIN, externalURL))
				.andExpect(status().isNotFound());
			
			tail = null;
			mockMVC.perform(get("/activate/{tail}", tail).header(HttpHeaders.ORIGIN, externalURL))
				.andExpect(status().isNotFound());
		}
				
		@Test
		void correct_creds() throws Exception {
			
			otpCache.invalidateAll();
			greenMail.purgeEmailFromAllMailboxes();
			
			LoginRequest loginRequest = new LoginRequest(PHONE, "superadmin");			
			mockMVC.perform(post("/login")
					.contentType(MediaType.APPLICATION_JSON)
					.content(mapper.writeValueAsString(loginRequest)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$").isString())
				.andExpect(content().string("Check your email"));
			
			Map<String, LoginRequest> map = otpCache.asMap();
			List<String> keys = new ArrayList<>(map.keySet());
			String code = keys.get(0);
			AccountDetails details = accountDetailsService.loadUserByUsername(loginRequest.getPhone());
			
			Awaitility.await().untilAsserted(() -> {
				assertEquals(true, greenMail.isRunning());
				MimeMessage receivedMessage = greenMail.getReceivedMessages()[0];
				assertEquals(1, receivedMessage.getAllRecipients().length);
				assertEquals(details.getAccount().getEmail(), receivedMessage.getAllRecipients()[0].toString());
				assertEquals("noreply@bankdemo.com", receivedMessage.getFrom()[0].toString());
				assertEquals("Login verification code", receivedMessage.getSubject());
				assertFalse(GreenMailUtil.getBody(receivedMessage).isEmpty());
				assertTrue(GreenMailUtil.getBody(receivedMessage).equals(code));
			});
		}
		
		@Test
		void wrong_password() throws Exception {
			
			LoginRequest loginRequest = new LoginRequest(PHONE, "localadmin");
			
			for(int i = 1; i < 4; i++) {
			mockMVC.perform(post("/login")
					.contentType(MediaType.APPLICATION_JSON)
					.content(mapper.writeValueAsString(loginRequest)))
				.andExpect(status().isUnauthorized())
				.andExpect(content().string(containsString("Bad credentials")))
				.andExpect(jsonPath("$").isString())
				.andExpect(result -> assertThat
					(result.getResolvedException() instanceof BadCredentialsException).isTrue())
				.andExpect(result -> assertEquals
					("Bad credentials", result.getResolvedException().getMessage()));
			}
			
			loginRequest = new LoginRequest(PHONE, "superadmin");
			mockMVC.perform(post("/login")
					.contentType(MediaType.APPLICATION_JSON)
					.content(mapper.writeValueAsString(loginRequest)))
				.andExpect(status().isUnauthorized())
				.andExpect(content().string(containsString("User is disabled")))
				.andExpect(jsonPath("$").isString())
				.andExpect(result -> assertThat
					(result.getResolvedException() instanceof DisabledException).isTrue())
				.andExpect(result -> assertEquals
					("User is disabled", result.getResolvedException().getMessage()));
		}
		
		@Test
		void absent_creds() throws Exception {
			
			LoginRequest loginRequest = new LoginRequest("4444444444", "blackmamba");
			mockMVC.perform(post("/login")
					.contentType(MediaType.APPLICATION_JSON)
					.content(mapper.writeValueAsString(loginRequest)))
				.andExpect(status().isNotFound())
				.andExpect(content().string(containsString("User 4444444444 not found")))
				.andExpect(jsonPath("$").isString())
				.andExpect(result -> assertThat
					(result.getResolvedException() instanceof UsernameNotFoundException).isTrue())
				.andExpect(result -> assertEquals
					("User 4444444444 not found", result.getResolvedException().getMessage()));
		}
		
		@Test
		void invalid_creds() throws Exception {
			
			LoginRequest loginRequest = new LoginRequest("00000", "super");
			mockMVC.perform(post("/login")
					.accept(MediaType.APPLICATION_JSON)
					.contentType(MediaType.APPLICATION_JSON)
					.content(mapper.writeValueAsString(loginRequest)))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$", hasItem("Please input phone number like a row of 10 digits")))
				.andExpect(jsonPath("$", hasItem("Password should be 10-60 symbols length")))
				.andExpect(jsonPath("$.length()", equalTo(2)))
				.andExpect(jsonPath("$").isArray())
			    .andExpect(result -> assertTrue
			    		(result.getResolvedException() instanceof MethodArgumentNotValidException));
		}
		
	}
	
	@WithMockUser(username = "0000000000", roles = "ADMIN")
	@Nested
	@TestInstance(Lifecycle.PER_CLASS)
	class AdminControllerIT{
		
		@Autowired
		private TestRestTemplate restTemplate;
		
		@Autowired
		private PlatformTransactionManager transactionManager;
		
		@Autowired
		private DataSource dataSource;
		private ResourceDatabasePopulator populator;
		
		@BeforeAll
		void prepare() {		
			populator = new ResourceDatabasePopulator();
			populator.addScripts(new ClassPathResource("test-operations-h2.sql"));
			populator.execute(dataSource);
		}
		
		@Value("${server.address}")
		private String uri;
		@Value("${local.server.port}")
		private int port;
		@Value("${server.servlet.context-path}")
		private String path;
		
	    @Autowired
	    @Qualifier("otpCache")
		private Cache<String, LoginRequest> otpCache;	    
	    
		@RegisterExtension
		GreenMailExtension greenMail = new GreenMailExtension(ServerSetupTest.SMTP)
		        .withConfiguration(GreenMailConfiguration.aConfig().withUser("irybov", "bankdemo"))
		        .withPerMethodLifecycle(false);
		
		private String generateJWT() throws Exception {
			
			final String PHONE = "0000000000";
			final LoginRequest loginRequest = new LoginRequest(PHONE, "superadmin");
			otpCache.invalidateAll();
						
			mockMVC.perform(post("/login")
					.contentType(MediaType.APPLICATION_JSON)
					.content(mapper.writeValueAsString(loginRequest)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$").isString())
				.andExpect(content().string("Check your email"));
			
			// ResponseEntity<String> response = 
			// 		restTemplate.postForEntity("/login", loginRequest, String.class);
			// assertEquals(response.getStatusCode(), org.springframework.http.HttpStatus.OK);
			// assertEquals(response.getBody(), "Check your email");
			
			Map<String, LoginRequest> map = otpCache.asMap();
			List<String> keys = new ArrayList<>(map.keySet());
			String code = keys.get(0);
			MvcResult result = mockMVC.perform(get("/token")
					.header(HttpHeaders.AUTHORIZATION, "OTP " + code))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$").isString())
				.andReturn();
			
		    // HttpHeaders headers = new HttpHeaders();
		    // headers.add(HttpHeaders.AUTHORIZATION, "OTP " + code);
	        // String url = "http://" + uri + ":" + port + path + "/token";
	        // UriComponentsBuilder uriBuilder = UriComponentsBuilder.fromUriString(url);
			// response = restTemplate.exchange(
			// 		uriBuilder.toUriString(), HttpMethod.GET, new HttpEntity<>(headers), String.class);
			// assertEquals(response.getStatusCode(), org.springframework.http.HttpStatus.OK);
		    // assertEquals(response.getBody().getClass(), String.class);
			
			return result.getResponse().getContentAsString();
			// return response.getBody();
		}
		
		@Test
		void can_get_clients_list() throws Exception {
			
			MvcResult result = mockMVC.perform(get("/accounts").accept(MediaType.APPLICATION_OCTET_STREAM))
				.andExpect(request().asyncStarted())
				.andReturn();
					
			mockMVC.perform(asyncDispatch(result))
				.andExpect(status().isOk())
				.andExpect(content().contentType(MediaType.APPLICATION_OCTET_STREAM_VALUE));
		}
		
		@ParameterizedTest
		@NullAndEmptySource
		void clients_empty_or_null_returns_ok(List<AccountResponse> emptyClients) throws Exception {
		    doReturn(emptyClients).when(accountService).getAll();

		    MvcResult result = mockMVC.perform(get("/accounts").accept(MediaType.APPLICATION_OCTET_STREAM))
		            .andExpect(request().asyncStarted())
		            .andReturn();

		    mockMVC.perform(asyncDispatch(result))
		            .andExpect(status().isOk())
		            .andExpect(content().contentType(MediaType.APPLICATION_OCTET_STREAM_VALUE))
		            .andExpect(header().string(HttpHeaders.CONTENT_ENCODING, "gzip"));
		}
	    
		@Test
		void can_change_account_status() throws Exception {
			
			mockMVC.perform(patch("/accounts/{id}/status", "1"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("false")));
		}
		
		@Test
		@Transactional(propagation = Propagation.NOT_SUPPORTED)
		void returns_conflict_when_account_is_locked() throws Exception {
		    int targetAccountId = 1;
		    CountDownLatch lockAcquired = new CountDownLatch(1);
		    CountDownLatch releaseLock = new CountDownLatch(1);
		    ExecutorService executor = Executors.newSingleThreadExecutor();

		    try {
		        Future<?> lockerTask = executor.submit(() -> {
		            TransactionTemplate txTemplate = new TransactionTemplate(transactionManager);
		            txTemplate.executeWithoutResult(status -> {
		                accountService.lockForUpdate(targetAccountId);
		                lockAcquired.countDown();
		                try {
		                    releaseLock.await(10, TimeUnit.SECONDS);
		                }
		                catch (InterruptedException e) {
		                    Thread.currentThread().interrupt();
		                }
		            });
		        });

		        assertTrue(lockAcquired.await(5, TimeUnit.SECONDS), "Background thread failed to acquire lock");

		        mockMVC.perform(patch("/accounts/{id}/status", targetAccountId))
		                .andExpect(status().isConflict())
		                .andExpect(header().string("Retry-After", "1"))
		                .andExpect(content().string(containsString("locked")));

		        releaseLock.countDown();
		        lockerTask.get(5, TimeUnit.SECONDS);
		    }
		    finally {
		        executor.shutdownNow();
		        if (dataSource instanceof HikariDataSource) {
		            ((HikariDataSource) dataSource).getHikariPoolMXBean().softEvictConnections();
		        }
		    }
		}

		@Test
		void can_change_bill_status() throws Exception {
			
			mockMVC.perform(patch("/bills/{id}/status", "1"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("false")));
		}
		
		@Test
		void returns_conflict_on_lock_exception() throws Exception {
		    doThrow(new CannotAcquireLockException("Simulated lock timeout"))
		            .when(billService).changeStatus(1);

		    mockMVC.perform(patch("/bills/{id}/status", "1"))
		            .andExpect(status().isConflict())
		            .andExpect(content().string(containsString("locked")));
		}

		@Test
		@Transactional(propagation = Propagation.NOT_SUPPORTED)
		void returns_conflict_when_bill_is_locked() throws Exception {
		    int targetBillId = 1;
		    CountDownLatch lockAcquired = new CountDownLatch(1);
		    CountDownLatch releaseLock = new CountDownLatch(1);
		    ExecutorService executor = Executors.newSingleThreadExecutor();

		    try {
		        Future<?> lockerTask = executor.submit(() -> {
		            TransactionTemplate txTemplate = new TransactionTemplate(transactionManager);
		            txTemplate.executeWithoutResult(status -> {
		                billService.lockForUpdate(targetBillId);
		                lockAcquired.countDown();
		                try {
		                    releaseLock.await(10, TimeUnit.SECONDS);
		                }
		                catch (InterruptedException e) {
		                    Thread.currentThread().interrupt();
		                }
		            });
		        });

		        assertTrue(lockAcquired.await(5, TimeUnit.SECONDS), "Background thread failed to acquire lock");

		        mockMVC.perform(patch("/bills/{id}/status", targetBillId))
		                .andExpect(status().isConflict())
		                .andExpect(header().string("Retry-After", "1"))
		                .andExpect(content().string(containsString("locked")));

		        releaseLock.countDown();
		        lockerTask.get(5, TimeUnit.SECONDS);
		    }
		    finally {
		        executor.shutdownNow();
		        if (dataSource instanceof HikariDataSource) {
		            ((HikariDataSource) dataSource).getHikariPoolMXBean().softEvictConnections();
		        }
		    }
		}
				
		@Test
		void input_mismatch_exception() throws Exception {
/*			assertThatThrownBy(() -> mockMVC.perform(get("/accounts/search/{phone}", "XXL"))
					.andExpect(status().isInternalServerError()))
					.hasCause(new InputMismatchException("Phone number should be of 10 digits"));*/
			mockMVC.perform(get("/accounts/{phone}/search", "XXL"))
				.andExpect(status().isBadRequest())
				.andExpect(content().string(containsString("Phone number should be of 10 digits")));
		}
		
		@Test
		void account_not_found_exception() throws Exception {
			
			String wrong = "4444444444";
			mockMVC.perform(get("/accounts/{phone}/search", wrong))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.report").value("Account with phone " + wrong + " not found"));
		}
		
		@Test
		void can_get_account_info() throws Exception {
			
			String phone = authentication().getName();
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
				.andExpect(jsonPath("$.bills.length()", is(2)));
		}

		@Test
		void can_get_operations_page() throws Exception {
			
		    HttpHeaders headers = new HttpHeaders();
		    String token = generateJWT();
		    headers.add(HttpHeaders.AUTHORIZATION, "Bearer " + token);
			HttpEntity<Void> entity = new HttpEntity<>(headers);

	        String url = "http://" + uri + ":" + port + path + "/operations/1/pageable";
	        UriComponentsBuilder uriBuilder = UriComponentsBuilder.fromUriString(url)
	          .queryParam("sort", "amount,asc")
	          .queryParam("sort", "id,desc")
	          .queryParam("page", 0)
	          .queryParam("size", 2);
			
	        ResponseEntity<Page<OperationResponse>> response = 
	        		restTemplate.exchange(uriBuilder.toUriString(), HttpMethod.GET, entity, 
	        				new ParameterizedTypeReference<Page<OperationResponse>>(){});
	        assertEquals(response.getStatusCode(), org.springframework.http.HttpStatus.OK);
	        assertEquals(response.getBody().getContent().size(), 2);
		}
		
		@Test
		void can_export_data_2_csv_file() throws Exception {
			
			MvcResult result = mockMVC.perform(get("/operations/{id}/print", "1").accept(MediaType.APPLICATION_OCTET_STREAM))
				.andExpect(request().asyncStarted())
				.andReturn();
				
			mockMVC.perform(asyncDispatch(result))
				.andExpect(status().isCreated())
				.andExpect(content().contentType(MediaType.APPLICATION_OCTET_STREAM_VALUE));
		}
		
		@Test
		void data_on_fetch_exception() throws Exception {
			
			MvcResult result = mockMVC.perform(get("/operations/{id}/print", "0").accept(MediaType.APPLICATION_OCTET_STREAM))
				.andExpect(request().asyncStarted())
				.andReturn();
					
			mockMVC.perform(asyncDispatch(result))
				.andExpect(status().isInternalServerError())
				.andExpect(content().bytes(new byte[0]));
		}
		
		@AfterAll void clear() {
//			populator.setScripts(new ClassPathResource("test-clean-data-pg.sql"));
//			populator.execute(dataSource);
			populator = null;
		}
		
	}
	
//	@Sql(statements = "INSERT INTO bankdemo.bills(is_active, balance, currency, account_id)"
//				 +" "+"VALUES('1', '10.00', 'USD', '1');")
	@WithMockUser(username = "1111111111", roles = "CLIENT")
	@Nested
	class BankControllerIT{
		
		@Autowired
		private ObjectMapper mapper;
		@Autowired
		private TestRestTemplate testRestTemplate;
		
		@Autowired
		private SseNotificationRegistry registry;
		
		private static final String PHONE = "1111111111";
		
		@Value("${server.address}")
		private String uri;
		@Value("${local.server.port}")
		private int port;
		@Value("${external.payment-service}")
		private String externalURL;
		
		@Test
		void authenticatedClientReceivesSsePayloadWithoutEventName() throws Exception {
		    MvcResult mvcResult = mockMVC.perform(get("/bills/notify")
		                    .accept(MediaType.TEXT_EVENT_STREAM))
		            .andExpect(request().asyncStarted())
		            .andReturn();

		    registry.send(PHONE, "{\"id\":1,\"income\":50.0}");
		    registry.complete(PHONE);

		    mockMVC.perform(asyncDispatch(mvcResult))
		            .andExpect(status().isOk())
		            .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_EVENT_STREAM))
		            .andExpect(content().string(containsString("data:{\"id\":1,\"income\":50.0}")));
		}

		@WithAnonymousUser
		@Test
		void anonymousUserCannotSubscribeToSse() throws Exception {
		    mockMVC.perform(get("/bills/notify")
		                    .accept(MediaType.TEXT_EVENT_STREAM))
		            .andExpect(status().isForbidden());
		}
		
		@Test
		void can_get_client_info() throws Exception {
			
			mockMVC.perform(get("/accounts/{phone}", PHONE))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.id").isNumber())
			.andExpect(jsonPath("$.createdAt").isNotEmpty())
			.andExpect(jsonPath("$.updatedAt").isNotEmpty())
			.andExpect(jsonPath("$.active").isBoolean())
			.andExpect(jsonPath("$.name").value("Kae"))
			.andExpect(jsonPath("$.surname").value("Yukawa"))
			.andExpect(jsonPath("$.phone").value(PHONE))
			.andExpect(jsonPath("$.birthday").isNotEmpty())
			.andExpect(jsonPath("$.bills").isArray())
			.andExpect(jsonPath("$.bills.length()", is(0)));
		}
		
		@Test
		void check_security_restriction() throws Exception {
			
			mockMVC.perform(get("/accounts/{phone}", "5555555555"))
			.andExpect(status().isForbidden())
			.andExpect(result -> assertEquals("Security restricted information", 
					   result.getResolvedException().getMessage()));
			
		    PasswordRequest pwDTO = new PasswordRequest("supervixen", "japanrocks");
		    mockMVC.perform(patch("/accounts/{phone}", "5555555555")
		            .contentType(MediaType.APPLICATION_JSON)
		            .content(mapper.writeValueAsString(pwDTO)))
		    .andExpect(status().isForbidden())
		    .andExpect(result -> assertEquals("Security restricted information", 
		               result.getResolvedException().getMessage()));
		}
		
		@Test
		void can_create_new_bill() throws Exception {
			
			mockMVC.perform(post("/bills")
					.contentType(MediaType.APPLICATION_JSON)
					.content(mapper.writeValueAsString(new BillRequest(PHONE, "RUB"))))
					.andExpect(status().isCreated())
					.andExpect(jsonPath("$.id").isNumber())
					.andExpect(jsonPath("$.createdAt").exists())
					.andExpect(jsonPath("$.updatedAt").isEmpty())
					.andExpect(jsonPath("$.active").value(true))
					.andExpect(jsonPath("$.balance").value("0.0"))
					.andExpect(jsonPath("$.currency").value("RUB"));
//					.andExpect(jsonPath("$.owner").exists());
		}
		
		@Test
		void bill_creation_failed() throws Exception {
			
			Assertions.assertThatThrownBy(() ->
			mockMVC.perform(post("/bills")
					.contentType(MediaType.APPLICATION_JSON)
					.content(mapper.writeValueAsString(new BillRequest(PHONE, "SCR"))))
				.andExpect(status().isBadRequest()))
				.hasCause(new RegistrationException("Wrong currency provided"));
		}	
		
		@Test
		void can_delete_own_bill() throws Exception {
			
			mockMVC.perform(delete("/bills/{id}", "1"))
					.andExpect(status().isOk());
		}
		
		@Test
		void check_bill_owner() throws Exception {
			
			mockMVC.perform(get("/bills/{id}", "1"))
				.andExpect(status().isOk())
				// .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_PLAIN))
				.andExpect(content().string(equalTo("Admin Adminov")));
			
/*		    HttpHeaders headers = new HttpHeaders();
		    headers.add(HttpHeaders.ACCEPT, MediaType.TEXT_PLAIN_VALUE);
			String response = testRestTemplate.withBasicAuth(PHONE, "supervixen")
					.getForObject("/bills/validate/{id}", String.class, "1");
			assertThat(response).contains("Admin Adminov");*/
		}
		
		@Test
		void owner_not_found() throws Exception {
			
			mockMVC.perform(get("/bills/{id}", "4"))
				.andExpect(status().isNotFound())
				// .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_PLAIN))
				.andExpect(content().string(containsString("Target bill with id: 4 not found")));
			
			mockMVC.perform(patch("/bills/{id}", "1")
										.param("recipient", String.valueOf(777))
//										.param("id", "1")
										.param("action", "transfer")
										.param("balance", "0.00")
										.param("amount", "0.00")
					)
					.andExpect(status().isNotFound())
					.andExpect(content().string(containsString
							  ("Target bill with id: " + 777 + " not found")));
		}
		
		@Test
		void wrong_format_input() throws Exception {
		    mockMVC.perform(patch("/bills/{id}", "1")
		                    .param("recipient", "XXX")
		                    .param("action", "transfer")
		                    .param("balance", "10.00"))
		            .andExpect(status().isBadRequest())
		            .andExpect(content().string("Please provide correct bill number"));
		}

		@Test
		void success_password_change() throws Exception {
			
			PasswordRequest pwDTO = new PasswordRequest("supervixen", "japanrocks");			
			
			mockMVC.perform(patch("/accounts/{phone}", PHONE)
						.contentType(MediaType.APPLICATION_JSON)
						.content(mapper.writeValueAsString(pwDTO)))
					.andExpect(status().isOk())
					.andExpect(content().string(containsString("Password changed")));
		}
		
		@Test
		void failure_password_change() throws Exception {
			
			PasswordRequest pwDTO = new PasswordRequest("superjapan", "vixenrocks");
			
			mockMVC.perform(patch("/accounts/{phone}", PHONE)
						.contentType(MediaType.APPLICATION_JSON)
						.content(mapper.writeValueAsString(pwDTO)))
					.andExpect(status().isConflict())
					.andExpect(content().string(containsString("Current password mismatch")));
		}
		
		@Test
		void password_binding_errors() throws Exception {
			
			PasswordRequest pwDTO = new PasswordRequest("black", "white");
			
			mockMVC.perform(patch("/accounts/{phone}", PHONE)
						.contentType(MediaType.APPLICATION_JSON)
						.content(mapper.writeValueAsString(pwDTO)))
					.andExpect(status().isBadRequest())
					.andExpect(content().string(containsString
							("Old password should be 10-60 symbols length")))
					.andExpect(content().string(containsString
							("New password should be 10-60 symbols length")))
				    .andExpect(result -> 
				      	assertTrue(result.getResolvedException() 
				      		instanceof MethodArgumentNotValidException));
		}
		
		@Test
		void wrong_bill_serial() throws Exception {
			
			wireMockServer.stubFor(WireMock.post(WireMock.urlEqualTo("/verify"))
					.willReturn(WireMock.aResponse()
					.withStatus(HttpStatus.NOT_FOUND_404)
					.withBody("No bill with serial 33 found")));
			
			mockMVC.perform(patch("/bills/{id}", "1")
									    .param("action", "external")
									    .param("balance", "5.00")
									    .param("amount", "5.00")
									    .param("bank", "Penkov")
									    .param("recipient", "33")
					)
					.andExpect(status().isNotFound())
					.andExpect(content().string(containsString("No bill with serial 33 found")));
			
			wireMockServer.verify(WireMock.exactly(1), 
					WireMock.postRequestedFor(WireMock.urlPathEqualTo("/verify")));			
		}
		
		@Test
		void wrong_bank_name() throws Exception {
			
			wireMockServer.stubFor(WireMock.post(WireMock.urlEqualTo("/verify"))
					.willReturn(WireMock.aResponse()
					.withStatus(HttpStatus.NOT_FOUND_404)
					.withBody("No bank with name Demo found")));
			
			mockMVC.perform(patch("/bills/{id}", "1")
									    .param("action", "external")
									    .param("balance", "5.00")
									    .param("amount", "5.00")
									    .param("bank", "Demo")
									    .param("recipient", "22")
					)
					.andExpect(status().isNotFound())
					.andExpect(content().string(containsString("No bank with name Demo found")));
			
			wireMockServer.verify(WireMock.exactly(1), 
					WireMock.postRequestedFor(WireMock.urlPathEqualTo("/verify")));				
		}
		
		@Test
		void connection_failure() throws Exception {
			
			wireMockServer.stubFor(WireMock.post(WireMock.urlEqualTo("/verify"))
					.willReturn(WireMock.aResponse()
					.withStatus(HttpStatus.SERVICE_UNAVAILABLE_503)
					.withBody("Service is temporary unavailable")));
			
			mockMVC.perform(patch("/bills/{id}", "1")
									    .param("action", "external")
									    .param("balance", "10.00")
									    .param("amount", "10.00")
									    .param("bank", "Penkov")
									    .param("recipient", "22")
					)
					.andExpect(status().isServiceUnavailable())
					.andExpect(content().string(containsString("Service is temporary unavailable")));
			
			wireMockServer.verify(WireMock.exactly(1), 
					WireMock.postRequestedFor(WireMock.urlPathEqualTo("/verify")));				
		}
		
		@Test
		void successful_payment() throws Exception {
			
			wireMockServer.stubFor(WireMock.post(WireMock.urlEqualTo("/verify"))
					.willReturn(WireMock.aResponse()
					.withStatus(HttpStatus.OK_200)
					.withBody("Data has been verified")));
			
			mockMVC.perform(patch("/bills/{id}", "1")
									    .param("action", "deposit")
									    .param("balance", "100.00")
									    .param("amount", "100.00")
					)
			.andExpect(status().isOk())
			.andExpect(content().string(containsString("Done!")));
			
			mockMVC.perform(patch("/bills/{id}", "1")
									    .param("action", "withdraw")
									    .param("balance", "10.00")
									    .param("amount", "10.00")
					)
			.andExpect(status().isOk())
			.andExpect(content().string(containsString("Done!")));
			
			mockMVC.perform(patch("/bills/{id}", "1")
										.param("action", "transfer")
										.param("balance", "10.00")
										.param("amount", "10.00")
										.param("recipient", "3")
					)
			.andExpect(status().isOk())
			.andExpect(content().string(containsString("Done!")));
			
			mockMVC.perform(patch("/bills/{id}", "1")
									    .param("action", "external")
									    .param("balance", "10.00")
									    .param("amount", "10.00")
									    .param("bank", "Penkov")
									    .param("recipient", "22")
					)
			.andExpect(status().isOk())
			.andExpect(content().string(containsString("Done!")));
			
			OperationRequest dto = new OperationRequest(777, 3, "USD", 0.01, "Demo");
			mockMVC.perform(post("/bills/external")
										.contentType(MediaType.APPLICATION_JSON)
										.content(mapper.writeValueAsString(dto))
							)
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("Successfully received")));
			
			dto = new OperationRequest(777, 2, "NOK", 0.01, "Demo");
		    HttpHeaders headers = new HttpHeaders();
		    headers.add(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE);
			HttpEntity<String> request = new HttpEntity<>(mapper.writeValueAsString(dto), headers);
			ResponseEntity<String> response = testRestTemplate.postForEntity("/bills/external", 
					request, String.class);
			assertThat(response.getStatusCode().value()).isEqualTo(HttpStatus.OK_200);
			assertThat(response.getBody()).isEqualTo("Successfully received");
			
			wireMockServer.verify(WireMock.exactly(1), 
					WireMock.postRequestedFor(WireMock.urlPathEqualTo("/verify")));
		}
		
		@Test
		void zero_amount_exception() throws Exception {
			
			wireMockServer.stubFor(WireMock.post(WireMock.urlEqualTo("/verify"))
					.willReturn(WireMock.aResponse()
					.withStatus(HttpStatus.OK_200)
					.withBody("Data has been verified")));
			
			mockMVC.perform(patch("/bills/{id}", "1")
								    .param("action", "deposit")
								    .param("balance", "10.00")
								    .param("amount", "0.00")
				)
				.andExpect(status().isBadRequest())
				.andExpect(content().string(containsString
						("Amount of money should be higher than zero")));
			
			mockMVC.perform(patch("/bills/{id}", "1")
								    .param("action", "withdraw")
								    .param("balance", "10.00")
								    .param("amount", "0.00")
				)
				.andExpect(status().isBadRequest())
				.andExpect(content().string(containsString
						("Amount of money should be higher than zero")));
			
			mockMVC.perform(patch("/bills/{id}", "1")
								    .param("action", "external")
								    .param("balance", "10.00")
								    .param("amount", "0.00")
								    .param("bank", "Penkov")
								    .param("recipient", "22")
				)
				.andExpect(status().isBadRequest())
				.andExpect(content().string(containsString
						("Amount of money should be higher than zero")));
			
			OperationRequest dto = new OperationRequest(777, 2, "SEA", 0.00, "Demo");
			mockMVC.perform(post("/bills/external").header("Origin", externalURL)
													.contentType(MediaType.APPLICATION_JSON)
													.content(mapper.writeValueAsString(dto))
							)
				.andExpect(status().isBadRequest())
				.andExpect(content().string(containsString
						("Amount of money should be at least 0.01")));
			
			wireMockServer.verify(WireMock.exactly(1), 
					WireMock.postRequestedFor(WireMock.urlPathEqualTo("/verify")));
		}
		
		@Test
		void negative_balance_exception() throws Exception {
			
			wireMockServer.stubFor(WireMock.post(WireMock.urlEqualTo("/verify"))
					.willReturn(WireMock.aResponse()
					.withStatus(HttpStatus.OK_200)
					.withBody("Data has been verified")));
			
			mockMVC.perform(patch("/bills/{id}", "1")
								    .param("action", "withdraw")
								    .param("balance", "10.00")
								    .param("amount", "10.01")
				)
				.andExpect(status().isBadRequest())
				.andExpect(content().string(containsString
						("Not enough money on bill 1")));
			
			mockMVC.perform(patch("/bills/{id}", "1")
								    .param("action", "external")
								    .param("balance", "10.00")
								    .param("amount", "10.01")
								    .param("bank", "Penkov")
								    .param("recipient", "22")
				)
				.andExpect(status().isBadRequest())
				.andExpect(content().string(containsString
						("Not enough money on bill 1")));
			
			wireMockServer.verify(WireMock.exactly(1), 
					WireMock.postRequestedFor(WireMock.urlPathEqualTo("/verify")));
		}
		
		@Test
		void same_bill_id_exception() throws Exception {
			
			mockMVC.perform(patch("/bills/{id}", "1")
				    			.param("recipient", "1")
							    .param("action", "transfer")
							    .param("balance", "10.00")
							    .param("amount", "10.00")
			)
			.andExpect(status().isBadRequest())
			.andExpect(content().string(containsString
					("Source and target bills should not be the same")));
		}
		
		@Test
		void external_same_bill_number_allowed() throws Exception {
		    wireMockServer.stubFor(WireMock.post(WireMock.urlEqualTo("/verify"))
		            .willReturn(WireMock.aResponse()
		                    .withStatus(HttpStatus.OK_200)
		                    .withBody("Data has been verified")));

		    mockMVC.perform(patch("/bills/{id}", "1")
		                    .param("action", "external")
		                    .param("balance", "10.00")
		                    .param("amount", "5.00")
		                    .param("bank", "Penkov")
		                    .param("recipient", "1"))
		            .andExpect(status().isOk())
		            .andExpect(content().string(containsString("Done!")));

		    OperationRequest dto = new OperationRequest(1, 1, "USD", 0.01, "Demo");
		    mockMVC.perform(post("/bills/external")
		                    .header(HttpHeaders.ORIGIN, externalURL)
		                    .contentType(MediaType.APPLICATION_JSON)
		                    .content(mapper.writeValueAsString(dto)))
		            .andExpect(status().isOk())
		            .andExpect(content().string(containsString("Successfully received")));

		    wireMockServer.verify(WireMock.exactly(1),
		            WireMock.postRequestedFor(WireMock.urlPathEqualTo("/verify")));

		    BillResponse updated = billService.getBillDTO(1);
		    assertThat(updated.getBalance()).isEqualByComparingTo("5.01");
		}
		
		@Test
		void currency_mismatch_exception() throws Exception {
			
			wireMockServer.stubFor(WireMock.post(WireMock.urlEqualTo("/verify"))
					.willReturn(WireMock.aResponse()
					.withStatus(HttpStatus.BAD_REQUEST_400)
					.withBody("Wrong currency type NOK for the target bill 22")));
			
			mockMVC.perform(patch("/bills/{id}", "1")
										.param("recipient", "2")
										.param("action", "transfer")
										.param("balance", "10.00")
										.param("amount", "10.00")
					)
					.andExpect(status().isBadRequest())
					.andExpect(content().string(containsString
							("Wrong currency type of the bill 2")));
			
			mockMVC.perform(patch("/bills/{id}", "1")
									    .param("action", "external")
									    .param("balance", "10.00")
									    .param("amount", "0.01")
									    .param("bank", "Penkov")
									    .param("recipient", "22")
					)
					.andExpect(status().isBadRequest())
					.andExpect(content().string(containsString
							("Wrong currency type NOK for the target bill 22")));
			
			OperationRequest dto = new OperationRequest(777, 2, "AUD", 0.01, "Demo");
			mockMVC.perform(post("/bills/external").header("Origin", externalURL)
													.contentType(MediaType.APPLICATION_JSON)
													.content(mapper.writeValueAsString(dto))
							)
				.andExpect(status().isBadRequest())
				.andExpect(content().string(containsString
						("Wrong currency type of the bill 2")));
			
			wireMockServer.verify(WireMock.exactly(1), 
					WireMock.postRequestedFor(WireMock.urlPathEqualTo("/verify")));
		}
		
		@Test
		void constraint_violation_exception() throws Exception {
			
			OperationRequest dto = new OperationRequest(1_000_000_000, -1, "yuan", -0.01, "Demo");
			mockMVC.perform(post("/bills/external").header("Origin", externalURL)
													.contentType(MediaType.APPLICATION_JSON)
													.content(mapper.writeValueAsString(dto))
							)
				.andExpect(status().isBadRequest())
				.andExpect(content().string(containsString("Sender's bill number should be less than 10 digits length")))
				.andExpect(content().string(containsString("Recipient's bill number should be positive")))
				.andExpect(content().string(containsString("Currency code should be 3 capital characters length")))
				.andExpect(content().string(containsString("Amount of money should be at least 0.01")));
			
			dto = new OperationRequest(null, null, " ", null, null);
			mockMVC.perform(post("/bills/external").header("Origin", externalURL)
													.contentType(MediaType.APPLICATION_JSON)
													.content(mapper.writeValueAsString(dto))
							)
				.andExpect(status().isBadRequest())
				.andExpect(content().string(containsString("Sender must not be null")))
				.andExpect(content().string(containsString("Recipient must not be null")))
				.andExpect(content().string(containsString("Currency must not be blank")))
				.andExpect(content().string(containsString("Amount must not be null")))
				.andExpect(content().string(containsString("Bank name must not be blank")));
		}
		
		@WithAnonymousUser
		@Test
		void check_cors_and_xml_support() throws Exception {
			
			mockMVC.perform(options("/bills/external")
					.header(HttpHeaders.ORIGIN, "http://localhorse:4567")
					.header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, RequestMethod.OPTIONS.name())
					)
				.andExpect(status().isForbidden());
			
			mockMVC.perform(options("/bills/external")
					.header(HttpHeaders.ORIGIN, externalURL)
					.header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, RequestMethod.OPTIONS.name())
					)
				.andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, externalURL))
				.andExpect(header().stringValues(HttpHeaders.ACCESS_CONTROL_ALLOW_METHODS, 
						RequestMethod.OPTIONS.name() + "," + RequestMethod.POST.name()))
				.andExpect(status().isOk());
			
			mockMVC.perform(post("/bills/external").header(HttpHeaders.ORIGIN, externalURL)
													.contentType(MediaType.APPLICATION_XML))
				.andExpect(status().isBadRequest());
			
			mockMVC.perform(post("/bills/external")
					.header(HttpHeaders.ORIGIN, "http://"+uri+":"+port)
					.header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, RequestMethod.POST.name())
													.contentType(MediaType.APPLICATION_XML))
				.andExpect(status().isForbidden());
		
			mockMVC.perform(post("/bills/external").header(HttpHeaders.ORIGIN, externalURL))
				.andExpect(status().isUnsupportedMediaType());
			
			XmlMapper xmlMapper = new XmlMapper();
			OperationRequest dto = new OperationRequest(777, 3, "USD", 0.01, "Demo");
			mockMVC.perform(post("/bills/external").header(HttpHeaders.ORIGIN, externalURL)
													.accept(MediaType.APPLICATION_XML)
													.contentType(MediaType.APPLICATION_XML)
													.content(xmlMapper.writeValueAsString(dto))
							)
				.andExpect(status().isOk())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_XML))
				.andExpect(content().string(containsString("Successfully received")));
		}
				
		@AfterEach
		void tear_down() {wireMockServer.resetAll();}
		
	}

	@TestInstance(TestInstance.Lifecycle.PER_CLASS)
	@Nested
	class MegaControllerIT{
		
	    @Autowired
	    ApplicationContext context;		
	    @Autowired
	    @Qualifier("otpCache")
		private Cache<String, LoginRequest> otpCache;
	    
		@Autowired
		private ActiveImpl activeImpl;

		@Value("${bean.service-impl}")
		private ImplMode initialImpl;
	    
		@RegisterExtension
		GreenMailExtension greenMail = new GreenMailExtension(ServerSetupTest.SMTP)
		        .withConfiguration(GreenMailConfiguration.aConfig().withUser("irybov", "bankdemo"))
		        .withPerMethodLifecycle(false);
		
		private static final String PHONE = "0000000000";
		private static final String PASSWORD = "superadmin";
		
		private String generateJWT(LoginRequest loginRequest) throws Exception {
			
			otpCache.invalidateAll();
			
			mockMVC.perform(post("/login")
					.contentType(MediaType.APPLICATION_JSON)
					.content(mapper.writeValueAsString(loginRequest)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$").isString())
				.andExpect(content().string("Check your email"));
			
			Map<String, LoginRequest> map = otpCache.asMap();
			List<String> keys = new ArrayList<>(map.keySet());
			String code = keys.get(0);
			MvcResult result = mockMVC.perform(get("/token")
					.header(HttpHeaders.AUTHORIZATION, "OTP " + code))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$").isString())
				.andReturn();
						
			return result.getResponse().getContentAsString();
		}
		
		@Test
		void target_beans_exist_for_every_mode() {
			for (ImplMode mode : ImplMode.values()) {
				assertThat(context.getBean("accountService" + mode.name())).isInstanceOf(AccountService.class);
				assertThat(context.getBean("billService" + mode.name())).isInstanceOf(BillService.class);
				assertThat(context.getBean("operationService" + mode.name())).isInstanceOf(OperationService.class);
			}
		}
		
		@Test
		void can_change_implementation() throws Exception {
			String token = generateJWT(new LoginRequest(PHONE, PASSWORD));
			mockMVC.perform(put("/control").header(
					HttpHeaders.AUTHORIZATION, "Bearer " + token).param("impl", "DAO"))
				.andExpect(status().isOk())
				.andExpect(content()
					.string(containsString("Services implementation has been switched to DAO")));
			assertThat(activeImpl.get()).isEqualTo(ImplMode.DAO);
	
			mockMVC.perform(put("/control").header(
					HttpHeaders.AUTHORIZATION, "Bearer " + token).param("impl", "JPA"))
				.andExpect(status().isOk())
				.andExpect(content()
						.string(containsString("Services implementation has been switched to JPA")));
			assertThat(activeImpl.get()).isEqualTo(ImplMode.JPA);
		}
				
		@Test
		void wrong_implementation_type() throws Exception {
			String token = generateJWT(new LoginRequest(PHONE, PASSWORD));
			String impl = "XXX";
			mockMVC.perform(put("/control").header(
					HttpHeaders.AUTHORIZATION, "Bearer " + token).param("impl", impl))
				.andExpect(status().isBadRequest())
				.andExpect(content()
						.string(containsString("Wrong implementation type " + impl + " specified, retry")));
		}
		
		@Test
		void credentials_forbidden() throws Exception {
			String token = generateJWT(new LoginRequest("1111111111", "supervixen"));
	        mockMVC.perform(put("/control").header(
	        		HttpHeaders.AUTHORIZATION, "Bearer " + token).param("impl", "XXX"))
				.andExpect(status().isForbidden());
		}
		
		@AfterEach
		void resetImplMode() {activeImpl.set(initialImpl);}
		
	}
		
	@TestInstance(TestInstance.Lifecycle.PER_CLASS)
	@Nested
	class CustomFiltersIT{
		
	    @Autowired
	    @Qualifier("otpCache")
		private Cache<String, LoginRequest> otpCache;	    
	    
		@RegisterExtension
		GreenMailExtension greenMail = new GreenMailExtension(ServerSetupTest.SMTP)
		        .withConfiguration(GreenMailConfiguration.aConfig().withUser("irybov", "bankdemo"))
		        .withPerMethodLifecycle(false);
		
		private static final String PHONE = "1111111111";
		private final LoginRequest loginRequest = new LoginRequest(PHONE, "supervixen");
		
		private String generateJWT() throws Exception {
			
			otpCache.invalidateAll();
						
			mockMVC.perform(post("/login")
					.contentType(MediaType.APPLICATION_JSON)
					.content(mapper.writeValueAsString(loginRequest)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$").isString())
				.andExpect(content().string("Check your email"));
			
			Map<String, LoginRequest> map = otpCache.asMap();
			List<String> keys = new ArrayList<>(map.keySet());
			String code = keys.get(0);
			MvcResult result = mockMVC.perform(get("/token")
					.header(HttpHeaders.AUTHORIZATION, "OTP " + code))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$").isString())
				.andReturn();
			
			return result.getResponse().getContentAsString();
		}
		
		@Test
		void incorrect_or_abscent_bearer() throws Exception {
			
			String token = generateJWT();
	        mockMVC.perform(put("/control").header(HttpHeaders.AUTHORIZATION, "Bear " + token))
				.andExpect(status().isForbidden());
	        
	        mockMVC.perform(put("/control"))
				.andExpect(status().isForbidden());
		}

		@Test
		void corrupted_or_abscent_token() throws Exception {
			
			String token = generateJWT();
		    mockMVC.perform(put("/control").header(
		    		HttpHeaders.AUTHORIZATION, "Bearer " + token + "fake"))
//		    	.andExpect(jsonPath("$").isString())
		    	.andExpect(content().string(containsString("Invalid token provided")))
//				.andExpect(error -> assertThat
//						(error.getResolvedException() instanceof AuthenticationException).isTrue())
				.andExpect(status().isExpectationFailed());			
			
		    mockMVC.perform(put("/control").header(HttpHeaders.AUTHORIZATION, "Bearer "))
//	    		.andExpect(jsonPath("$").isString())
	    		.andExpect(content().string(containsString("No token provided with Bearer")))
//				.andExpect(error -> assertThat
//						(error.getResolvedException() instanceof AuthenticationException).isTrue())
				.andExpect(status().isExpectationFailed());
		}
		
		@Test
		void wrong_request_method() throws Exception {
			
			Assertions.assertThatThrownBy(() ->
			mockMVC.perform(put("/token").header(HttpHeaders.AUTHORIZATION, "OTP " + "1234"))
				.andExpect(status().isMethodNotAllowed())
				.andExpect(result -> assertThat
					(result.getResolvedException() instanceof AuthenticationServiceException).isTrue())
				.andExpect(result -> assertEquals
					("Authentication method not supported: " + result.getRequest().getMethod(), 
								result.getResolvedException().getMessage())));
		}
		
		@Test
		void absent_otp_header() throws Exception {
			
			Assertions.assertThatThrownBy(() ->
			mockMVC.perform(post("/token"))
				.andExpect(status().isExpectationFailed())
				.andExpect(result -> assertThat
					(result.getResolvedException() instanceof InsufficientAuthenticationException).isTrue())
				.andExpect(result -> assertEquals
					("No OTP header present", result.getResolvedException().getMessage())));
		}
		
		@Test
		void empty_code_provided() throws Exception {
			
			Assertions.assertThatThrownBy(() ->
			mockMVC.perform(post("/token").header(HttpHeaders.AUTHORIZATION, "OTP " + " "))
				.andExpect(status().isExpectationFailed())
				.andExpect(result -> assertThat
					(result.getResolvedException() instanceof InsufficientAuthenticationException).isTrue())
				.andExpect(result -> assertEquals
					("No code provided with header", result.getResolvedException().getMessage())));
		}
		
		@Test
		void invalid_code_format() throws Exception {
			
			Assertions.assertThatThrownBy(() ->
			mockMVC.perform(post("/token").header(HttpHeaders.AUTHORIZATION, "OTP " + "xyz"))
				.andExpect(status().isExpectationFailed())
				.andExpect(result -> assertThat
					(result.getResolvedException() instanceof BadCredentialsException).isTrue())
				.andExpect(result -> assertEquals
					("Invalid format of code", result.getResolvedException().getMessage())));
		}
		
		@Test
		void wrong_or_expired_code() throws Exception {
			
			Assertions.assertThatThrownBy(() ->
			mockMVC.perform(post("/token").header(HttpHeaders.AUTHORIZATION, "OTP " + "1234"))
				.andExpect(status().isExpectationFailed())
				.andExpect(result -> assertThat
					(result.getResolvedException() instanceof AuthenticationCredentialsNotFoundException).isTrue())
				.andExpect(result -> assertEquals
					("Wrong or expired code", result.getResolvedException().getMessage())));
			
			mockMVC.perform(post("/login")
					.contentType(MediaType.APPLICATION_JSON)
					.content(mapper.writeValueAsString(loginRequest)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$").isString())
				.andExpect(content().string("Check your email"));
			
			Map<String, LoginRequest> map = otpCache.asMap();
			List<String> keys = new ArrayList<>(map.keySet());
			String code = keys.get(0);
			otpCache.invalidate(code);
			
			Assertions.assertThatThrownBy(() ->
			mockMVC.perform(post("/token").header(HttpHeaders.AUTHORIZATION, "OTP " + code))
				.andExpect(status().isExpectationFailed())
				.andExpect(result -> assertThat
					(result.getResolvedException() instanceof AuthenticationCredentialsNotFoundException).isTrue())
				.andExpect(result -> assertEquals
					("Wrong or expired code", result.getResolvedException().getMessage())));
		}
		
	}
	
	@AfterAll
	static void clear() {wireMockServer.stop();}
	
}
