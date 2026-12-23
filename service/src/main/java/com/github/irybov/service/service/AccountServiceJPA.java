package com.github.irybov.service.service;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.github.irybov.database.entity.Account;
import com.github.irybov.database.entity.Bill;
import com.github.irybov.database.entity.Role;
import com.github.irybov.database.jpa.AccountJPA;
import com.github.irybov.service.dto.AccountRequest;
import com.github.irybov.service.dto.AccountResponse;
import com.github.irybov.service.dto.BillRequest;
import com.github.irybov.service.dto.BillResponse;
import com.github.irybov.service.exception.RegistrationException;
import com.github.irybov.service.mapper.AccountMapper;
import com.github.irybov.service.mapper.BillMapper;
import com.github.irybov.service.mapper.CycleAvoidingMappingContext;

import jakarta.persistence.EntityNotFoundException;

@Service
@Transactional
public class AccountServiceJPA implements AccountService {
	
	@Autowired
	private AccountMapper accountMapper;
	@Autowired
	private BillMapper billMapper;
	@Autowired
	private AccountJPA accountJPA;
	
	@Autowired
	@Qualifier("billServiceAlias")
	private BillService billService;

	@Autowired
	private PasswordEncoder bCryptPasswordEncoder;
	
	public void saveAccount(AccountRequest accountRequest) {
		
		if (accountRequest.getBirthday().until(LocalDate.now(), ChronoUnit.YEARS) < 18) {
			throw new RegistrationException("You must be 18+ to register");
		}
		
		Account account = accountMapper.toModel(accountRequest, new CycleAvoidingMappingContext());
		account.setPassword(bCryptPasswordEncoder.encode(accountRequest.getPassword()));
		account.addRole(Role.CLIENT);
		
		accountJPA.save(account);
	}
	
	@Transactional(readOnly = true, noRollbackFor = Exception.class)
	public AccountResponse getFullDTO(String phone) {
		Optional<Account> optional = accountJPA.getWithBills(phone);
		Account account = optional.orElseThrow(() -> 
				new EntityNotFoundException("Account with phone " + phone + " not found"));
		AccountResponse dto = accountMapper.toDTO(account, new CycleAvoidingMappingContext());
		return dto;
	}
	
	@Transactional(readOnly = true, noRollbackFor = Exception.class)
	public AccountResponse getAccountDTO(String phone) {
		return accountMapper.toDTO(getAccount(phone), new CycleAvoidingMappingContext());
	}
//	@Transactional(propagation = Propagation.MANDATORY, readOnly = true)
	Account getAccount(String phone) {
		Optional<Account> optional = accountJPA.findByPhone(phone);
		Account account = optional.orElseThrow(() -> 
				new EntityNotFoundException("Account with phone " + phone + " not found"));
		return account;
	}
	Account getAccount(int id) {
	    return accountJPA.findByIdForUpdate(id)
	            .orElseThrow(() -> new EntityNotFoundException("Target account with id: " + id + " not found"));
	}

	@Override
	@Transactional(propagation = Propagation.MANDATORY)
	public void lockForUpdate(int id) {
	    getAccount(id);
	}
	
	@Transactional(propagation = Propagation.MANDATORY)
	void updateAccount(Account account) {
		accountJPA.save(account);
	}
	
	@Transactional(readOnly = true, noRollbackFor = Exception.class)
	public boolean verifyAccount(String phone, String current) throws EntityNotFoundException{
		if(getAccount(phone).getPhone() == null || !phone.equals(current)) {
			return false;
		}
		return true;
	}
	
	@Transactional(readOnly = true, noRollbackFor = Exception.class)
	public Optional<String> getPhone(String phone){
		return accountJPA.getPhone(phone);
	}
	
	public BillResponse addBill(BillRequest billRequest) {
		Account account = getAccount(billRequest.getPhone());
		Bill bill = new Bill(billRequest.getCurrency(), true, account);
		billService.saveBill(bill);
		account.addBill(bill);
		updateAccount(account);
		return billMapper.toDTO(bill, new CycleAvoidingMappingContext());
	}
	
	public void changePassword(String phone, String password) {
		Account account = getAccount(phone);
		account.setPassword(bCryptPasswordEncoder.encode(password));
		updateAccount(account);
	}
	@Transactional(readOnly = true, noRollbackFor = Exception.class)
	public boolean comparePassword(String oldPassword, String phone) {
		Account account = getAccount(phone);
		return bCryptPasswordEncoder.matches(oldPassword, account.getPassword());
	}

	public Boolean changeStatus(int id) {
		Account account = getAccount(id);
		account.setActive(!account.isActive());
		updateAccount(account);
		return account.isActive();
	}

	@Transactional(readOnly = true, noRollbackFor = Exception.class)
	public List<AccountResponse> getAll() {		
		return accountMapper.toList(accountJPA.getAll(), new CycleAvoidingMappingContext());
	}
	
}
