package com.github.irybov.web.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import com.fasterxml.jackson.databind.ObjectMapper;

import io.swagger.v3.oas.annotations.tags.Tag;

@Tag(name = "Abstrcat controller, parent of all controllers")
abstract class BaseController {
	
    @Autowired
    ApplicationContext context;
    
	@Autowired
	ObjectMapper mapper;

	Authentication authentication() {return SecurityContextHolder.getContext().getAuthentication();}
	
}
