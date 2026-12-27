package com.github.irybov.web.security;

import java.io.IOException;
import java.util.regex.Pattern;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.irybov.service.dto.LoginRequest;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

//@Component
public class OTPFilter extends OncePerRequestFilter {
	
	@Autowired
	private AuthenticationManager authenticationManager;
	private final AuthenticationEntryPoint authenticationEntryPoint = new OTPAuthenticationEntryPoint();
	private final RequestMatcher allowedPath = PathPatternRequestMatcher.withDefaults().matcher("/token");
	
	@Autowired
	@Qualifier("otpCache")
	private Cache<String, LoginRequest> cache;

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
			throws ServletException, IOException {
		
        if(!this.allowedPath.matches(request)) {
            filterChain.doFilter(request, response);
            return;
        }		
		if(!request.getMethod().equals("GET")) {
//			response.setStatus(HttpStatus.METHOD_NOT_ALLOWED.value());
			throw new AuthenticationServiceException("Authentication method not supported: " + request.getMethod());
		}
		
		String header = request.getHeader(HttpHeaders.AUTHORIZATION);
		if(header != null && header.startsWith("OTP ")) {
			
			String code = header.substring(4).trim();
//			code.trim();
			if(code == null || code.isEmpty()) {
				this.authenticationEntryPoint.commence(request, response, 
						new InsufficientAuthenticationException("No code provided with header"));
//			    response.resetBuffer();
//				response.sendError(HttpServletResponse.SC_EXPECTATION_FAILED);
//			    response.getOutputStream().print("No code provided with header");
//			    response.flushBuffer();
				return;
			}
			
			Pattern pattern = Pattern.compile("^\\d{4}$");
			if(!pattern.matcher(code).matches()) {
				this.authenticationEntryPoint.commence(request, response, 
						new BadCredentialsException("Invalid format of code"));
//			    response.resetBuffer();
//				response.sendError(HttpServletResponse.SC_EXPECTATION_FAILED);
//			    response.getOutputStream().print("Invalid format of code");
//			    response.flushBuffer();
				return;
			}
			
			LoginRequest loginRequest = cache.getIfPresent(code);
			if(loginRequest == null) {
				this.authenticationEntryPoint.commence(request, response, 
						new AuthenticationCredentialsNotFoundException("Wrong or expired code"));
//			    response.resetBuffer();
//				response.sendError(HttpServletResponse.SC_EXPECTATION_FAILED);
//			    response.getOutputStream().print("Wrong or expired code");
//			    response.flushBuffer();
				return;
			}
			try {
				UsernamePasswordAuthenticationToken authRequest = 
				        new UsernamePasswordAuthenticationToken(loginRequest.getPhone(), loginRequest.getPassword());
				authRequest.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
				Authentication authentication = this.authenticationManager.authenticate(authRequest);
				SecurityContextHolder.getContext().setAuthentication(authentication);
//				cache.invalidate(code);
				filterChain.doFilter(request, response);
			}
			catch (AuthenticationException exc) {
				SecurityContextHolder.clearContext();
				this.authenticationEntryPoint.commence(request, response, exc);
			}
		}
//		filterChain.doFilter(request, response);
		else {
			this.authenticationEntryPoint.commence(request, response, 
					new InsufficientAuthenticationException("No OTP header present"));
//		    response.resetBuffer();
//			response.sendError(HttpServletResponse.SC_EXPECTATION_FAILED);
//			response.getOutputStream().print("No OTP header present");
//		    response.flushBuffer();
		}
	}

}
