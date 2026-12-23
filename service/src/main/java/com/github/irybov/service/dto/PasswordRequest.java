package com.github.irybov.service.dto;

import jakarta.validation.constraints.NotBlank;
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
public class PasswordRequest {

	@JsonProperty("oldPassword")
	@NotBlank
	@Size(min=10, max=60, message = "Old password should be 10-60 symbols length")
	private String oldPassword;
	
	@JsonProperty("newPassword")
	@NotBlank
	@Size(min=10, max=60, message = "New password should be 10-60 symbols length")
	private String newPassword;
	
}
