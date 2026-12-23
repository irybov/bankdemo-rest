package com.github.irybov.service.service;

import java.time.OffsetDateTime;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.github.irybov.database.common.QPredicate;
import com.github.irybov.database.entity.Operation;
import com.github.irybov.database.entity.QOperation;
import com.github.irybov.database.jpa.OperationJPA;
import com.github.irybov.service.dto.OperationResponse;
import com.github.irybov.service.mapper.OperationMapper;
import com.querydsl.core.types.ExpressionUtils;
import com.querydsl.core.types.Predicate;

@Service
@Transactional(readOnly = true, noRollbackFor = Exception.class)
public class OperationServiceJPA implements OperationService {
	
	@Autowired
	private OperationMapper mapStruct;
	
	@Autowired
	private OperationJPA operationJPA;
	
	public OperationResponse getOne(long id) {
		return mapStruct.toDTO(operationJPA.getReferenceById(id));
	}
	
	public List<OperationResponse> getAll(int id) {
		return mapStruct.toList(operationJPA.findBySenderOrRecipientOrderByIdDesc(id, id));
	}
	
	public Page<OperationResponse> getPage(int id, String action, double minval, double maxval,
			OffsetDateTime mindate, OffsetDateTime maxdate, Pageable pageable){
		
		Predicate or = QPredicate.builder()
				.add(id, QOperation.operation.sender::eq)
				.add(id, QOperation.operation.recipient::eq)
				.buildOr();
		Predicate and = QPredicate.builder()
				.add(action, QOperation.operation.action::like)
				.add(minval, maxval, QOperation.operation.amount::between)
				.add(mindate, maxdate, QOperation.operation.createdAt::between)
				.buildAnd();
		Predicate where = ExpressionUtils.allOf(or, and);
		
		return operationJPA.findAll(where, pageable)				
				.map(source -> mapStruct.toDTO(source));
	}
	
	@Transactional(readOnly = false, propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
	public void save(Operation operation) {operationJPA.saveAndFlush(operation);}
	
}
