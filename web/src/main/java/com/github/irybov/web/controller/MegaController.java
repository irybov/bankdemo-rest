package com.github.irybov.web.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.github.irybov.service.domain.ActiveImpl;
import com.github.irybov.service.domain.ImplMode;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;

@Tag(name = "Special controller for runtime switch of model's layer type")
@Slf4j
@RestController
public class MegaController extends BaseController {
	
	@Autowired
	private ActiveImpl activeImpl;
	
	@Operation(description = "Switchs model's layer type wired to defined controllers")
	@ApiResponses(value = 
		{@ApiResponse(responseCode = "200", content = @Content(mediaType = "text/plain")), 
		 @ApiResponse(responseCode = "400", content = @Content(mediaType = "text/plain"))})
	@PreAuthorize("hasRole('ADMIN')")
	@PutMapping("/control")
	public String changeServiceImpl(@RequestParam String impl, HttpServletResponse response) {

	    ImplMode target;
	    try {
	        target = ImplMode.valueOf(impl);
	    }
	    catch (IllegalArgumentException ex) {
	        response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
	        log.warn("Admin {} tried to switch services implementation to {}",
	                authentication().getName(), impl);
	        return String.format("Wrong implementation type %s specified, retry", impl);
	    }

	    activeImpl.set(target);
	    log.info("Admin {} has switched services implementation to {}",
	            authentication().getName(), target);
	    return "Services implementation has been switched to " + target;
	}
	
}
