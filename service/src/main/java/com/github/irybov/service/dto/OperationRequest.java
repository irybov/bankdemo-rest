package com.github.irybov.service.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Schema(description = "External payment data object")
@Getter
@AllArgsConstructor
@NoArgsConstructor
public class OperationRequest {

	@Schema(description = "Sender's bill number", required = true, example = "999_999_999")
	@JsonProperty("sender")
	@NotNull(message = "Sender must not be null")
	@Max(value = 999_999_999, message = "Sender's bill number should be less than 10 digits length")
	@Positive(message = "Sender's bill number should be positive number")
	private Integer sender;
	
	@Schema(description = "Recepient's bill number", required = true, example = "999_999_999")
	@JsonProperty("recipient")
	@NotNull(message = "Recipient must not be null")
	@Max(value = 999_999_999, message = "Recipient's bill number should be less than 10 digits length")
	@Positive(message = "Recipient's bill number should be positive")
	private Integer recipient;
	
	@Schema(description = "Currency's standard name", required = true, example = "USD")
	@JsonProperty("currency")
	@NotBlank(message = "Currency must not be blank")
	@Pattern(regexp = "^[A-Z]{3}$", message = "Currency code should be 3 capital characters length")
	private String currency;
	
	@Schema(description = "Amount of money", required = true, example = "9.99")
	@JsonProperty("amount")
	@NotNull(message = "Amount must not be null")
	@DecimalMin(value = "0.01", message = "Amount of money should be at least 0.01")
	@Digits(integer = 12, fraction = 2, message = "Amount must have up to 12 integer digits and 2 fraction digits")
	private Double amount;
	
	@Schema(description = "Name of bank", required = true, example = "Demo")
	@JsonProperty("bank")
	@NotBlank(message = "Bank name must not be blank")
	@Size(max = 30, message = "Bank name must not exceed 30 characters")
	private String bank;
	
}
