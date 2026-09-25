package com.github.irybov.database.dao;

import static org.assertj.core.api.AssertionsForClassTypes.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.mockito.InjectMocks;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.util.ReflectionTestUtils;

import com.github.irybov.database.PostgreSQLContainerInitializer;
import com.github.irybov.database.config.ModuleConfig;
import com.github.irybov.database.dao.BillDAO;
import com.github.irybov.database.entity.Account;
import com.github.irybov.database.entity.Bill;

@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@DataJpaTest
@ContextConfiguration(classes = ModuleConfig.class, initializers = PostgreSQLContainerInitializer.class)
class BillDAOTest {
	
	@PersistenceContext
	private EntityManager entityManager;
	@InjectMocks
	private BillDAO billDAO;
	
	private Bill bill;
	private Account account;
	
	@BeforeAll
	void prepare() {
		ReflectionTestUtils.setField(billDAO, "entityManager", entityManager);
	}
	
	@BeforeEach
	void set_up() {
		entityManager.createNativeQuery("DELETE FROM {h-schema}bills").executeUpdate();
		account = new Account
				("Emilia", "Clarke", "5555555555", "clarke@greenmail.io", LocalDate.of(1986, 10, 23), "westendgirl", true);
		entityManager.persist(account);
		bill = new Bill("SEA", true, account);
		billDAO.saveBill(bill);
	}

	@Test
	void multi_test() {
		
		int id = bill.getId();
		Bill fromDB = billDAO.getBill(id);
		assertThat(fromDB).isEqualTo(bill);
		fromDB.setBalance(fromDB.getBalance().add(BigDecimal.valueOf(9.99)));
		billDAO.updateBill(fromDB);
		Bill updated = billDAO.getBill(id);
		assertThat(updated.getBalance()).isEqualTo(BigDecimal.valueOf(9.99));
		assertThat(updated).isEqualTo(fromDB);
		billDAO.deleteBill(id);
		List<Bill> bills = billDAO.getAll();
		assertThat(bills.size()).isEqualTo(0);
		
		bills = billDAO.getByOwner(4);
		assertThat(bills.size()).isEqualTo(0);
	}
	
    @AfterEach
    void tear_down() {
    	entityManager.clear();
    	bill = null;
    	account = null;
    }

}
