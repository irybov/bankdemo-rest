package com.github.irybov.database.jpa;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.querydsl.QuerydslPredicateExecutor;

import com.github.irybov.database.entity.Operation;

public interface OperationJPA extends JpaRepository<Operation, Long>, QuerydslPredicateExecutor<Operation> {

	List<Operation> findBySenderOrRecipientOrderByIdDesc(int sender, int recipient);
	
}
