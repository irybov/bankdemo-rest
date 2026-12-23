package com.github.irybov.service.service;

import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.BDDAssertions.then;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;

import java.time.LocalDate;
import java.time.Month;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.bcrypt.BCrypt;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import com.github.irybov.database.entity.Account;
import com.github.irybov.database.entity.Bill;
import com.github.irybov.database.entity.Role;
import com.github.irybov.database.jpa.AccountJPA;
import com.github.irybov.service.dto.AccountRequest;
import com.github.irybov.service.dto.AccountResponse;
import com.github.irybov.service.dto.BillRequest;
import com.github.irybov.service.dto.BillResponse;
import com.github.irybov.service.exception.RegistrationException;
import com.github.irybov.service.mapper.AccountMapperImpl;
import com.github.irybov.service.mapper.BillMapperImpl;
import com.github.irybov.service.mapper.CycleAvoidingMappingContext;

@ExtendWith(MockitoExtension.class)
class AccountServiceJPATest {

	@Spy
	private AccountMapperImpl accountMapper;
	@Spy
	private BillMapperImpl billMapper;
	@Mock
	private BillService billService;
	@Spy
	private BCryptPasswordEncoder bCryptPasswordEncoder;
	@Mock
	private AccountJPA accountJPA;
	@InjectMocks
	private AccountServiceJPA accountService;

	private String phone;
	private Account adminEntity;

	@BeforeEach
	void setUp() {
		phone = "0000000000";
		adminEntity = new Account("Admin", "Adminov", "0000000000", "adminov@greenmail.io",
				LocalDate.of(2001, 1, 1), BCrypt.hashpw("superadmin", BCrypt.gensalt(4)), true);
	}

	@Test
	void add_new_bills_and_get_them() {
		String currency = "SEA";
		Bill billOne = new Bill(currency, true, adminEntity);
		Bill billTwo = new Bill(currency, true, adminEntity);

		given(accountJPA.findByPhone(phone)).willReturn(Optional.of(adminEntity));
		doAnswer(invocation -> {
			adminEntity.addBill(billOne);
			adminEntity.addBill(billTwo);
			return adminEntity;
		}).when(accountJPA).save(adminEntity);

		then(accountService.addBill(new BillRequest(phone, currency)))
				.isExactlyInstanceOf(BillResponse.class);
		verify(accountJPA).findByPhone(phone);

		List<BillResponse> dtos = billMapper.toList(adminEntity.getBills(),
				new CycleAvoidingMappingContext());
		given(billService.getAll(anyInt())).willReturn(dtos);
		then(billService.getAll(anyInt())).hasSize(3);
		verify(billService).getAll(anyInt());
	}

	@Test
	void can_get_phone_if_presents() {
		given(accountJPA.getPhone(phone)).willReturn(Optional.of(phone));
		then(accountService.getPhone(phone).get())
				.isExactlyInstanceOf(String.class)
				.hasSize(phone.length());
		verify(accountJPA).getPhone(phone);
	}

	@Test
	void can_not_get_phone() {
		given(accountJPA.getPhone(phone)).willReturn(null);
		then(accountService.getPhone(phone)).isNull();
		verify(accountJPA).getPhone(phone);
	}

	@Test
	void can_get_single_account() {
		given(accountJPA.findByPhone(phone)).willReturn(Optional.of(adminEntity));
		then(accountService.getAccount(phone)).isExactlyInstanceOf(Account.class);
		verify(accountJPA).findByPhone(phone);
	}
	@Test
	void can_get_accounts_list() {
		Account vixenEntity = new Account("Kae", "Yukawa", "1111111111", "yukawa@greenmail.io",
				LocalDate.of(1985, Month.AUGUST, 31), "supervixen", true);
		vixenEntity.addRole(Role.CLIENT);
		vixenEntity.setId(3);
		vixenEntity.setBills(new ArrayList<>());

		Account blondeEntity = new Account("Hannah", "Waddingham", "2222222222", "waddingham@greenmail.io",
				LocalDate.of(1974, Month.JULY, 28), "bustyblonde", true);
		blondeEntity.addRole(Role.CLIENT);
		blondeEntity.setId(2);
		blondeEntity.setBills(new ArrayList<>());

		Account gingerEntity = new Account("Ella", "Hughes", "3333333333", "hughes@greenmail.io",
				LocalDate.of(1995, Month.JUNE, 13), "gingerchick", true);
		gingerEntity.addRole(Role.CLIENT);
		gingerEntity.addRole(Role.ADMIN);
		gingerEntity.setId(1);
		gingerEntity.setBills(new ArrayList<>());

		List<Account> clients = new ArrayList<>();
		Collections.addAll(clients, vixenEntity, blondeEntity, gingerEntity);
		clients.sort((a1, a2) -> a1.getId() - a2.getId());

		given(accountJPA.getAll()).willReturn(clients);
		then(accountService.getAll())
				.hasSameSizeAs(clients)
				.isSortedAccordingTo((a1, a2) -> a1.getId() - a2.getId())
				.containsAll(new ArrayList<AccountResponse>());
		org.mockito.BDDMockito.then(accountJPA).should().getAll();
	}

	@Test
	void can_change_status() {
		// Note: Change findById to findByIdForUpdate if AccountServiceJPA.changeStatus was updated like BillServiceJPA
		given(accountJPA.findByIdForUpdate(anyInt())).willReturn(Optional.of(adminEntity));
		then(accountService.changeStatus(anyInt())).isFalse();
		verify(accountJPA).findByIdForUpdate(anyInt());
	}

	@Test
	void can_change_password() {
		String password = "nightrider";
		given(accountJPA.findByPhone(phone)).willReturn(Optional.of(adminEntity));
		doAnswer(invocation -> {
			adminEntity.setPassword(password);
			return adminEntity;
		}).when(accountJPA).save(adminEntity);

		accountService.changePassword(phone, password);

		verify(accountJPA).findByPhone(phone);
		then(adminEntity.getPassword()).isEqualTo(password);
	}

	@Test
	void password_comparison() {
		given(accountJPA.findByPhone(phone)).willReturn(Optional.of(adminEntity));

		then(accountService.comparePassword("superadmin", phone)).isTrue();

		verify(accountJPA).findByPhone(phone);
		verify(bCryptPasswordEncoder).matches("superadmin", adminEntity.getPassword());
	}

	@Test
	void save_and_verify_identity() {
		AccountRequest accountRequestDTO = new AccountRequest();
		accountRequestDTO.setBirthday(LocalDate.of(2001, 1, 1));
		accountRequestDTO.setName("Admin");
		accountRequestDTO.setPassword("superadmin");
		accountRequestDTO.setPhone("0000000000");
		accountRequestDTO.setSurname("Adminov");

		accountService.saveAccount(accountRequestDTO);

		ArgumentCaptor<Account> argumentCaptor = ArgumentCaptor.forClass(Account.class);
		org.mockito.BDDMockito.then(accountJPA).should().save(argumentCaptor.capture());

		given(accountJPA.findByPhone(phone)).willReturn(Optional.of(adminEntity));
		then(accountService.verifyAccount(phone, adminEntity.getPhone())).isTrue();
		org.mockito.BDDMockito.then(accountJPA).should().findByPhone(phone);
	}

	@Test
	void save_and_catch_exceptions() {
		AccountRequest accountRequestDTO = new AccountRequest();
		accountRequestDTO.setBirthday(LocalDate.now().minusYears(10L));
		accountRequestDTO.setName("Admin");
		accountRequestDTO.setPassword("superadmin");
		accountRequestDTO.setPhone("0000000000");
		accountRequestDTO.setSurname("Adminov");

		assertThatExceptionOfType(RegistrationException.class)
				.isThrownBy(() -> accountService.saveAccount(accountRequestDTO));

		accountRequestDTO.setBirthday(LocalDate.now().minusYears(20L));
		doThrow(new DataIntegrityViolationException(null)).when(accountJPA).save(adminEntity);

		assertThatExceptionOfType(DataIntegrityViolationException.class)
				.isThrownBy(() -> accountService.saveAccount(accountRequestDTO));
		org.mockito.BDDMockito.then(accountJPA).should().save(adminEntity);
	}
}
