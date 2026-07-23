package com.github.irybov.web.controller;

import jakarta.servlet.http.HttpServletResponse;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.support.DefaultSingletonBeanRegistry;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.github.irybov.service.security.AccountDetailsService;
import com.github.irybov.service.security.UnlockService;
import com.github.irybov.service.service.AccountService;
import com.github.irybov.service.service.BillService;
import com.github.irybov.service.service.OperationService;
import com.github.irybov.web.security.LoginListener;

import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.media.Content;
import lombok.extern.slf4j.Slf4j;

@Tag(name = "Special controller for runtime switch of model's layer type")
@Slf4j
@RestController
public class MegaController extends BaseController {
	
	@Operation(description = "Switchs model's layer type wired to defined controllers")
	@ApiResponses(value = 
		{@ApiResponse(responseCode = "200", content = @Content(mediaType = "text/plain")), 
		 @ApiResponse(responseCode = "400", content = @Content(mediaType = "text/plain"))})
	@PreAuthorize("hasRole('ADMIN')")
	@PutMapping("/control")
	public String changeServiceImpl(@RequestParam String impl, HttpServletResponse response) {

	    DefaultSingletonBeanRegistry registry = 
	    		(DefaultSingletonBeanRegistry) context.getAutowireCapableBeanFactory();
	    
	    if(impl.equals("JPA") || impl.equals("DAO")) {
	    	
		    registry.destroySingleton("accountServiceAlias");
		    AccountService as = (AccountService) context.getBean("accountService" + impl);
	    	registry.registerSingleton("accountServiceAlias", as);
		    registry.destroySingleton("billServiceAlias");
	    	BillService bs = (BillService) context.getBean("billService" + impl);
	    	registry.registerSingleton("billServiceAlias", bs);
		    registry.destroySingleton("operationServiceAlias");
	    	OperationService os = (OperationService) context.getBean("operationService" + impl);
	    	registry.registerSingleton("operationServiceAlias", os);
	    	
	    	AccountDetailsService ad = (AccountDetailsService) context.getBean("accountDetailsService");
	    	ad.setImpl(impl);
	    	UnlockService us = (UnlockService) context.getBean("unlockService");
	    	us.setImpl(impl);
	    	LoginListener ll = (LoginListener) context.getBean("loginListener");
	    	ll.setImpl(impl);
	    	
			log.info("Admin {} has switched services impementation to {}",
					authentication().getName(), impl);
	    	return "Services impementation has been switched to " + impl;
	    }
	    else {
			response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
			log.warn("Admin {} tried to switch services impementation to {}",
					authentication().getName(), impl);
			return String.format("Wrong implementation type %s specified, retry", impl);
	    }
	}
/*	
	@PreAuthorize("hasRole('ADMIN')")
	@GetMapping("/csrf")
    public CsrfToken getToken(CsrfToken token) {
        return token;
    }
	*/
}
