package com.github.irybov.web.exception;

import java.util.ArrayList;
import java.util.List;

import org.springframework.dao.DataAccessException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.transaction.TransactionSystemException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import com.github.irybov.service.exception.PaymentException;
import com.github.irybov.web.controller.AdminController;
import com.github.irybov.web.controller.AuthController;
import com.github.irybov.web.controller.BankController;

import jakarta.persistence.PersistenceException;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;

@RestControllerAdvice(assignableTypes = {BankController.class, AuthController.class, AdminController.class})
@Slf4j
public class GlobalExceptionHandler {

	@ResponseStatus(HttpStatus.BAD_REQUEST)
	@ExceptionHandler(ConstraintViolationException.class)
	List<String> handleConstraintValidation(ConstraintViolationException exc) {		
				
		List<String> errors = new ArrayList<String>();
	    for(ConstraintViolation<?> violation : exc.getConstraintViolations()) {
	    	errors.add(violation.getMessage());
	    }
		return errors;
	}
	
	@ResponseStatus(HttpStatus.BAD_REQUEST)
	@ExceptionHandler(MethodArgumentNotValidException.class)
	List<String> handleMethodArgumentNotValid(MethodArgumentNotValidException exc) {		
				
	    List<String> errors = new ArrayList<String>();
	    for(FieldError error : exc.getBindingResult().getFieldErrors()) {
	        errors.add(error.getDefaultMessage());
	    }
		return errors;
	}
	
	@ResponseStatus(HttpStatus.BAD_REQUEST)
	@ExceptionHandler(NumberFormatException.class)
	String handleNumberFormatException(NumberFormatException exc) {
	    log.warn("Invalid number format: {}", exc.getMessage());
	    return "Please provide correct bill number";
	}
	
	@ResponseStatus(HttpStatus.BAD_REQUEST)
	@ExceptionHandler(PaymentException.class)
	String handlePaymentException(PaymentException exc) {
	    log.warn("Payment processing error: {}", exc.getMessage());
	    return exc.getMessage();
	}
	
	@ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
	@ExceptionHandler(value = {PersistenceException.class, DataAccessException.class})
	String handleRuntimeException(RuntimeException exc) {
		log.warn(exc.getMessage(), exc);
		return exc instanceof DataAccessException
				? "Database error occurred. Password was not changed."
				: exc.getMessage();
	}
	
	@ResponseStatus(HttpStatus.UNAUTHORIZED)
	@ExceptionHandler(value = {BadCredentialsException.class, DisabledException.class})
	String handleAuthenticationException(AuthenticationException exc) {
		log.warn(exc.getMessage(), exc);
		return exc.getMessage();
	}
	
	@ResponseStatus(HttpStatus.NOT_FOUND)
	@ExceptionHandler(UsernameNotFoundException.class)
	String handleUsernameNotFoundException(UsernameNotFoundException exc) {
		log.warn(exc.getMessage(), exc);
		return exc.getMessage();
	}
	
    @ExceptionHandler({PessimisticLockingFailureException.class, TransactionSystemException.class})
    @ResponseBody
    public ResponseEntity<String> handleLockException(RuntimeException ex) {
        if (isLockTimeoutOrConcurrencyError(ex)) {
            return ResponseEntity
                    .status(HttpStatus.CONFLICT)
                    .header("Retry-After", "1")
                    .body("Resource is currently locked by another operation. Please retry.");
        }
        throw ex;
    }

    private boolean isLockTimeoutOrConcurrencyError(Throwable ex) {
        Throwable current = ex;
        while (current != null) {
            if (current instanceof PessimisticLockingFailureException
                    || current instanceof jakarta.persistence.LockTimeoutException
                    || current instanceof jakarta.persistence.PessimisticLockException) {
                return true;
            }
            String msg = current.getMessage();
            if (msg != null && (msg.contains("Concurrent update in table")
                    || msg.contains("is locked by tx")
                    || msg.contains("lock timeout")
                    || msg.contains("deadlock detected")
                    || msg.contains("Unable to rollback against JDBC Connection"))) {
                return true;
            }
            for (Throwable suppressed : current.getSuppressed()) {
                if (isLockTimeoutOrConcurrencyError(suppressed)) {
                    return true;
                }
            }
            current = current.getCause();
        }
        return false;
    }
}
