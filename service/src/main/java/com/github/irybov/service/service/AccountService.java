package com.github.irybov.service.service;

import java.util.List;
import java.util.Optional;

import com.github.irybov.service.dto.AccountRequest;
import com.github.irybov.service.dto.AccountResponse;
import com.github.irybov.service.dto.BillRequest;
import com.github.irybov.service.dto.BillResponse;

public interface AccountService {

	void saveAccount(AccountRequest accountRequestDTO);
	
	AccountResponse getAccountDTO(String phone);
	
	boolean verifyAccount(String phone, String current);
	
	BillResponse addBill(BillRequest billRequest);
	
	void changePassword(String phone, String password);
	
	boolean comparePassword(String oldPassword, String phone);
	
	Boolean changeStatus(int id);
	
	Optional<String> getPhone(String phone);
	
	List<AccountResponse> getAll();
	
	AccountResponse getFullDTO(String phone);
	
    default void lockForUpdate(int id) {
        throw new UnsupportedOperationException("lockForUpdate is not implemented");
    }
}
