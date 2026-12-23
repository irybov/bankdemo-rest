package com.github.irybov.database.entity;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import lombok.AccessLevel;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

@Entity
@Table(name="bills", schema = "bankdemo")
@Data
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Bill {

	@EqualsAndHashCode.Exclude
	@Id
	@GeneratedValue(strategy=GenerationType.IDENTITY)
	@Column(updatable = false)
	private Integer id;

	@Column(updatable = false)
	private OffsetDateTime createdAt;
	
	private OffsetDateTime updatedAt;
	
	@Column(nullable = false)
	private boolean isActive;
	
	@Column(nullable = false, columnDefinition = "Decimal(19,2) default '0.00'", scale = 2, precision = 2)
	private BigDecimal balance = BigDecimal.valueOf(0.00).setScale(2);

	@Column(nullable = false, length=3, updatable = false)
	private String currency;
	
	@ManyToOne(cascade = {CascadeType.MERGE, 
						  CascadeType.PERSIST, 
						  CascadeType.DETACH, 
						  CascadeType.REFRESH}, 
						  fetch=FetchType.LAZY)
	@JoinColumn(name="account_id", nullable = false, updatable = false)
	private Account owner;
	
	public Bill(String currency, boolean isActive, Account owner) {		
		this.currency = currency;
		this.isActive = isActive;
		this.owner = owner;
	}
	
	@PrePersist
	protected void onCreate() {
		createdAt = OffsetDateTime.now().truncatedTo(ChronoUnit.MICROS);
	}
	@PreUpdate
	protected void onUpdate() {
		updatedAt = OffsetDateTime.now().truncatedTo(ChronoUnit.MICROS);
	}
	
}
