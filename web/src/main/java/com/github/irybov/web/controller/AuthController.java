package com.github.irybov.web.controller;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Controller;
import org.springframework.util.ConcurrentReferenceHashMap;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.validation.Validator;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseBody;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.irybov.service.dto.AccountRequest;
import com.github.irybov.service.dto.LoginRequest;
import com.github.irybov.service.security.AccountDetails;
import com.github.irybov.service.security.AccountDetailsService;
import com.github.irybov.service.security.EmailService;
import com.github.irybov.service.service.AccountService;
import com.github.irybov.web.security.JWTUtility;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.mail.MessagingException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.extern.slf4j.Slf4j;

@Tag(name = "Controller for users authorization and registration")
@Slf4j
@Validated
@Controller
public class AuthController extends BaseController {
	
	private final AccountService accountService;
	private final JWTUtility jwtUtility;
	private final AuthenticationManager authenticationManager;
	private final AccountDetailsService accountDetailsService;
	private final EmailService emailService;
	private final Cache<String, AccountRequest> pendingAccountsCache;
	private final Cache<String, LoginRequest> otpCache;
	private final Validator accountValidator;
	
	public AuthController(
			@Qualifier("beforeCreateAccountValidator") Validator accountValidator, 
			@Qualifier("accountServiceAlias") AccountService accountService, 
			JWTUtility jwtUtility, 
			AuthenticationManager authenticationManager, 
			AccountDetailsService accountDetailsService, 
			EmailService emailService, 
			@Qualifier("pendingAccountsCache") Cache<String, AccountRequest> pendingAccountsCache, 
			@Qualifier("otpCache") Cache<String, LoginRequest> otpCache) {
		this.accountValidator = accountValidator;
		this.accountService = accountService;
		this.jwtUtility = jwtUtility;
		this.authenticationManager = authenticationManager;
		this.accountDetailsService = accountDetailsService;
		this.emailService = emailService;
		this.pendingAccountsCache = pendingAccountsCache;
		this.otpCache = otpCache;
	}

	@Operation(description = "Sends OTP to email")
	@ApiResponses(value = 
		{@ApiResponse(responseCode = "200", content = @Content(mediaType = MediaType.TEXT_PLAIN_VALUE)), 
		 @ApiResponse(responseCode = "400", content = @Content(array = @ArraySchema(schema = @Schema(implementation = String.class)))), 
		 @ApiResponse(responseCode = "401", content = @Content(mediaType = MediaType.TEXT_PLAIN_VALUE)), 
		 @ApiResponse(responseCode = "404", content = @Content(mediaType = MediaType.TEXT_PLAIN_VALUE))})
	@PostMapping(value = "/login", produces = MediaType.APPLICATION_JSON_VALUE)
	@ResponseBody
	public String getCode(@Valid @RequestBody LoginRequest loginRequest, HttpServletRequest request) {
		
	    UsernamePasswordAuthenticationToken authRequest = 
	            new UsernamePasswordAuthenticationToken(loginRequest.getPhone(), loginRequest.getPassword());
	    authRequest.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
		authenticationManager.authenticate(authRequest);
		
		AccountDetails details = accountDetailsService.loadUserByUsername(loginRequest.getPhone());
		String code = emailService.sendVerificationCode(details.getAccount().getEmail());
		otpCache.put(code, loginRequest);
		return "Check your email";
	}
	
	@Operation(description = "Returns JWT")
	@ApiResponses(value = 
		{@ApiResponse(responseCode = "200", content = @Content(mediaType = MediaType.TEXT_PLAIN_VALUE)), 
		 @ApiResponse(responseCode = "417", content = @Content(mediaType = MediaType.TEXT_PLAIN_VALUE))})
	@GetMapping("/token")
	@ResponseBody
	public String getToken(Authentication authentication) {
		UserDetails userDetails = (UserDetails) authentication.getPrincipal();
		return jwtUtility.generate(userDetails);
	}
	
	@Operation(description = "Registers new account")
	@ApiResponses(value = 
		{@ApiResponse(responseCode = "200", description = "Check you email", content = @Content(mediaType = MediaType.TEXT_PLAIN_VALUE)), 
		 @ApiResponse(responseCode = "400", content = @Content(array = @ArraySchema(schema = @Schema(implementation = String.class)))), 
		 @ApiResponse(responseCode = "500", content = @Content(mediaType = MediaType.TEXT_PLAIN_VALUE))})
	@PostMapping(value = "/register", produces = MediaType.APPLICATION_JSON_VALUE)
	public ResponseEntity<?> confirmRegistration(@RequestBody AccountRequest accountRequest, BindingResult result) {
		
		accountValidator.validate(accountRequest, result);
		if(result.hasErrors()) {
		    List<String> errors = new ArrayList<String>();
		    List<FieldError> results = result.getFieldErrors();
		    for(FieldError error : results) {
		        errors.add(error.getDefaultMessage());
		    }
			log.warn("{}", results);
			return ResponseEntity.badRequest().body(errors);
		}
		
		String key = null;
		try {
			key = emailService.sendActivationLink(accountRequest.getEmail());
		}
		catch (MessagingException exc) {
			log.error(exc.getMessage(), exc);
			return ResponseEntity.internalServerError().body(exc.getMessage());
		}
		pendingAccountsCache.asMap().putIfAbsent(key, accountRequest);
		return ResponseEntity.ok("Check your email");
	}

	@Operation(description = "Acivates account by email link")
	@ApiResponses(value = 
		{@ApiResponse(responseCode = "201", description = "Your account has been created", content = @Content(mediaType = MediaType.TEXT_PLAIN_VALUE)), 
		 @ApiResponse(responseCode = "400", content = @Content(array = @ArraySchema(schema = @Schema(implementation = String.class)))),
		 @ApiResponse(responseCode = "409", content = @Content(mediaType = MediaType.TEXT_PLAIN_VALUE)),
		 @ApiResponse(responseCode = "410", description = "Link has been expired, try to register again", content = @Content(mediaType = MediaType.TEXT_PLAIN_VALUE))})
	@GetMapping("/activate/{tail}")
//	@Validated
	public ResponseEntity<String> activateAccount(@PathVariable 
			@NotBlank(message = "Path variable must not be blank") 
			@Size(min=8, max=8, message = "Path variable should be 8 chars length") String tail) {
		
		AccountRequest accountRequest = pendingAccountsCache.asMap().remove(tail);
		if (accountRequest != null) {
			try {
				accountService.saveAccount(accountRequest);
				return new ResponseEntity<String>("Your account has been created", HttpStatus.CREATED);
			}
			catch (RuntimeException exc) {
				log.error(exc.getMessage(), exc);
				return new ResponseEntity<String>(exc.getMessage(), HttpStatus.CONFLICT);
			}
		}
		return new ResponseEntity<String>("Link has been expired, try to register again", HttpStatus.GONE);
	}

}
