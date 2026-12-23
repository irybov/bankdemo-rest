package com.github.irybov.service.service;

import java.time.OffsetDateTime;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.github.irybov.database.dao.OperationDAO;
import com.github.irybov.database.entity.Operation;
import com.github.irybov.service.dto.OperationResponse;
import com.github.irybov.service.mapper.OperationMapper;

@Service
@Transactional(readOnly = true, noRollbackFor = Exception.class)
public class OperationServiceDAO implements OperationService {
	
	@Autowired
	private OperationMapper mapStruct;

	@Autowired
	private OperationDAO operationDAO;
	
	public OperationResponse getOne(long id) {
		return mapStruct.toDTO(operationDAO.getById(id));
	}
	
	public List<OperationResponse> getAll(int id) {
		return mapStruct.toList(operationDAO.getAll(id)); 
	}
	
	public Page<OperationResponse> getPage(int id, String action, double minval, double maxval,
			OffsetDateTime mindate, OffsetDateTime maxdate, Pageable pageable) {
		return operationDAO.getPage(id, action, minval, maxval, mindate, maxdate, pageable)
				.map(source -> mapStruct.toDTO(source));
	}
	
	@Transactional(readOnly = false, propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
	public void save(Operation operation) {operationDAO.save(operation);}
	
}
