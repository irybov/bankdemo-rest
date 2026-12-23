package com.github.irybov.database.dao;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.Month;
import java.time.OffsetDateTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ContextConfiguration;

import com.github.irybov.database.PostgreSQLContainerInitializer;
import com.github.irybov.database.config.ModuleConfig;
import com.github.irybov.database.entity.Account;
import com.github.irybov.database.entity.LoginFailure;
import com.github.irybov.database.entity.LoginSuccess;

@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@DataJpaTest
@Import(LoginDAO.class)
@ContextConfiguration(classes = ModuleConfig.class, initializers = PostgreSQLContainerInitializer.class)
class LoginDAOTest {

	@Autowired
	private TestEntityManager entityManager;

	@Autowired
	private LoginDAO loginDAO;

	private Account account;

	@BeforeEach
	void setUp() {
		account = new Account("Kylie", "Bunbury", "4444444444", "bunbury@greenmail.io",
				LocalDate.of(1989, Month.JANUARY, 30), "blackmamba", true);
		entityManager.persist(account);
		flushAndClear();
	}

	@Test
	void getByTime_returnsOnlyRecentFailuresForAccount() {
		OffsetDateTime now = OffsetDateTime.now();

		loginDAO.saveLogin(LoginSuccess.builder()
				.account(account)
				.sourceIp("127.0.0.1")
				.createdAt(now)
				.build());

		loginDAO.saveLogin(LoginFailure.builder()
				.account(account)
				.sourceIp("127.0.0.1")
				.createdAt(now.minusHours(2L))
				.build());

		for (int i = 0; i < 3; i++) {
			loginDAO.saveLogin(LoginFailure.builder()
					.account(account)
					.sourceIp("127.0.0.1")
					.createdAt(now.minusMinutes(10L))
					.build());
		}
		flushAndClear();

		List<LoginFailure> recent = loginDAO.getByTime(account.getId(), now.minusHours(1L));
		assertThat(recent).hasSize(3);
	}

	private void flushAndClear() {
		entityManager.flush();
		entityManager.clear();
	}
}
