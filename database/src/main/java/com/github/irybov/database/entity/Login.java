package com.github.irybov.database.entity;

import java.time.OffsetDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorColumn;
import jakarta.persistence.DiscriminatorType;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Inheritance;
import jakarta.persistence.InheritanceType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
//import javax.persistence.MappedSuperclass;
import jakarta.persistence.Table;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;


@SuperBuilder
@Getter
@Entity
//@MappedSuperclass
@Table(name="logins", schema = "bankdemo")
@Inheritance(strategy = InheritanceType.SINGLE_TABLE)
@DiscriminatorColumn(name = "event", discriminatorType = DiscriminatorType.STRING)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public abstract class Login {

	@Id
	@GeneratedValue(strategy=GenerationType.IDENTITY)
	@Column(updatable = false)
	private Long id;
	
	@Column(nullable = false, updatable = false)
	private OffsetDateTime createdAt;
	
	@Column(nullable = false, updatable = false)
	private String sourceIp;
	
    @ManyToOne(fetch = FetchType.EAGER, optional = true)
    @JoinColumn(name="account_id", nullable = false, updatable = false)
	private Account account;
    
    @Column(insertable = false, nullable = false, updatable = false)
    private String event;
	
}
