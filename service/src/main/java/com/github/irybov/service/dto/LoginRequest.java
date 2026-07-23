package com.github.irybov.service.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import com.fasterxml.jackson.annotation.JsonProperty;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Schema
@Getter
@AllArgsConstructor
@NoArgsConstructor
public class LoginRequest {
	
	@JsonProperty("phone")
	@NotBlank(message = "Phone number must not be blank")
	@Pattern(regexp = "^\\d{10}$", message = "Please input phone number like a row of 10 digits")
	private String phone;

	@JsonProperty("password")
	@NotBlank(message = "Password must not be blank")
	@Size(min=10, max=60, message = "Password should be 10-60 symbols length")
	private String password;

}
