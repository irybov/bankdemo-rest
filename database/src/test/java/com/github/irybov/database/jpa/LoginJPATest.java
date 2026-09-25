package com.github.irybov.database.jpa;

import static org.assertj.core.api.AssertionsForClassTypes.assertThat;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.transaction.support.TransactionTemplate;

import com.github.irybov.database.PostgreSQLContainerInitializer;
import com.github.irybov.database.config.ModuleConfig;
import com.github.irybov.database.entity.Account;
import com.github.irybov.database.entity.Login;
import com.github.irybov.database.entity.LoginFailure;
import com.github.irybov.database.entity.LoginSuccess;
import com.github.irybov.database.entity.LoginFailure.LoginFailureBuilder;
import com.github.irybov.database.entity.LoginSuccess.LoginSuccessBuilder;
import com.github.irybov.database.jpa.AccountJPA;
import com.github.irybov.database.jpa.LoginJPA;

@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@DataJpaTest
@ContextConfiguration(classes = ModuleConfig.class, initializers = PostgreSQLContainerInitializer.class)
class LoginJPATest {
	
	@Autowired
	private LoginJPA loginJPA;
    private LoginSuccessBuilder<?, ?> success;
    private LoginFailureBuilder<?, ?> failure;
    private List<Login> logins;
	@Autowired
	private AccountJPA accountJPA;
	private Account account;
    @Autowired
    private TransactionTemplate template;
	
	@BeforeAll
	void prepare() {
		template.executeWithoutResult(status ->  {accountJPA.deleteAll();});
		account = new Account
				("Emilia", "Clarke", "5555555555", "clarke@greenmail.io", LocalDate.of(1986, 10, 23), "westendgirl", true);
		account = template.execute(status ->  {return accountJPA.save(account);});	
		
		logins = new ArrayList<>();
		success = LoginSuccess.builder();
		Login successful = success
								.account(account)
								.sourceIp("XYZ")
								.createdAt(OffsetDateTime.now())
								.build();
		logins.add(successful);
		failure = LoginFailure.builder();
		for(int i = 0; i < 3; i++) {
			Login fail = failure
							.account(account)
							.sourceIp("XYZ")
							.createdAt(OffsetDateTime.now())
							.build();
			logins.add(fail);
		}
		template.executeWithoutResult(status ->  {loginJPA.saveAll(logins);});
	}

	@Test
	void can_retrieve_login_fails() {
		assertThat(loginJPA.findByAccountIdAndCreatedAtIsAfter
				(account.getId(), OffsetDateTime.now().minusHours(1L)).size() == 3);
	}

    @AfterAll
    void clear() {
    	account = null;
    	logins = null;
    	success = null;
    	failure = null;
    }
	
}
