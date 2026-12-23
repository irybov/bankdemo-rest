package com.github.irybov.service.service;

import java.math.BigDecimal;
import java.util.List;

//import org.modelmapper.ModelMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.github.irybov.database.entity.Bill;
import com.github.irybov.database.entity.Operation;
import com.github.irybov.database.jpa.BillJPA;
import com.github.irybov.service.domain.BillRules;
import com.github.irybov.service.domain.OperationEvent;
import com.github.irybov.service.dto.BillResponse;
import com.github.irybov.service.mapper.BillMapper;
import com.github.irybov.service.mapper.CycleAvoidingMappingContext;

import jakarta.persistence.EntityNotFoundException;

@Service
@Transactional
public class BillServiceJPA implements BillService {

	@Autowired
	private BillMapper mapStruct;
	@Autowired
	private BillJPA billJPA;
    @Autowired
    private ApplicationEventPublisher publisher;
	
	@Transactional(propagation = Propagation.MANDATORY)
	public void saveBill(Bill bill) {
		billJPA.saveAndFlush(bill);
	}
	
	@Transactional(propagation = Propagation.MANDATORY)
	void updateBill(Bill bill) {
		billJPA.save(bill);
	}
	
	public void deleteBill(int id) {
		billJPA.deleteById(id);
	}
	
	@Transactional(readOnly = true, noRollbackFor = Exception.class)
	public BillResponse getBillDTO(int id) throws EntityNotFoundException {
		Bill bill = billJPA.findById(id)
				.orElseThrow(() -> new EntityNotFoundException("Target bill with id: " + id + " not found"));
		return mapStruct.toDTO(bill, new CycleAvoidingMappingContext());
	}

	Bill getBill(int id) {
		return billJPA.findByIdForUpdate(id)
				.orElseThrow(() -> new EntityNotFoundException("Target bill with id: " + id + " not found"));
	}

	public void deposit(Operation operation) {
		BigDecimal amount = BillRules.requirePositiveAmount(operation.getAmount());
		int id = BillRules.requireBillId(operation.getRecipient(), "recipient");

		Bill bill = getBill(id);
		BillRules.requireActive(bill);
		BillRules.requireCurrency(bill, operation.getCurrency());

		bill.setBalance(bill.getBalance().add(amount));
		updateBill(bill);
		publisher.publishEvent(new OperationEvent(this, operation));
	}

	public void withdraw(Operation operation) {
		BigDecimal amount = BillRules.requirePositiveAmount(operation.getAmount());
		int id = BillRules.requireBillId(operation.getSender(), "sender");

		Bill bill = getBill(id);
		BillRules.requireActive(bill);
		BillRules.requireCurrency(bill, operation.getCurrency());
		BillRules.requireEnoughFunds(bill, amount);

		bill.setBalance(bill.getBalance().subtract(amount));
		updateBill(bill);
		publisher.publishEvent(new OperationEvent(this, operation));
	}

	public void transfer(Operation operation) {
		BigDecimal amount = BillRules.requirePositiveAmount(operation.getAmount());
		int from = BillRules.requireBillId(operation.getSender(), "sender");
		int to = BillRules.requireBillId(operation.getRecipient(), "recipient");
		BillRules.requireDifferentBills(from, to);

		Bill first = getBill(Math.min(from, to));
		Bill second = getBill(Math.max(from, to));
		Bill sender = (from < to) ? first : second;
		Bill target = (from < to) ? second : first;

		BillRules.requireActive(sender);
		BillRules.requireActive(target);
		BillRules.requireCurrency(sender, operation.getCurrency());
		BillRules.requireCurrency(target, sender.getCurrency());
		BillRules.requireEnoughFunds(sender, amount);

		target.setBalance(target.getBalance().add(amount));
		sender.setBalance(sender.getBalance().subtract(amount));
		updateBill(target);
		updateBill(sender);
		publisher.publishEvent(new OperationEvent(this, operation));
	}

	public void external(Operation operation) {
		BigDecimal amount = BillRules.requirePositiveAmount(operation.getAmount());
		int to = BillRules.requireBillId(operation.getRecipient(), "recipient");

		Bill target = getBill(to);
		BillRules.requireActive(target);
		BillRules.requireCurrency(target, operation.getCurrency());

		target.setBalance(target.getBalance().add(amount));
		updateBill(target);
		publisher.publishEvent(new OperationEvent(this, operation));
	}

	public void outward(Operation operation) {
		BigDecimal amount = BillRules.requirePositiveAmount(operation.getAmount());
		int from = BillRules.requireBillId(operation.getSender(), "sender");

		Bill sender = getBill(from);
		BillRules.requireActive(sender);
		BillRules.requireCurrency(sender, operation.getCurrency());
		BillRules.requireEnoughFunds(sender, amount);

		sender.setBalance(sender.getBalance().subtract(amount));
		updateBill(sender);
		publisher.publishEvent(new OperationEvent(this, operation));
	}

	public boolean changeStatus(int id) {
		Bill bill = getBill(id);
		bill.setActive(!bill.isActive());
		updateBill(bill);
		return bill.isActive();
	}

	@Transactional(readOnly = true)
	public List<BillResponse> getAll(int id) {
		return mapStruct.toList(billJPA.findByOwnerId(id), new CycleAvoidingMappingContext());
	}
	
	@Override
	@Transactional(propagation = Propagation.MANDATORY)
	public void lockForUpdate(int id) {
	    billJPA.findByIdForUpdate(id).orElseThrow();
	}
}
