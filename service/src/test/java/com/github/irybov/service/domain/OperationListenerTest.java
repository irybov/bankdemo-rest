package com.github.irybov.service.domain;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;

import com.github.irybov.database.entity.Operation;
import com.github.irybov.service.service.OperationService;

@ExtendWith(SpringExtension.class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@Import(OperationListener.class)
class OperationListenerTest {
	
	@TestConfiguration
	@EnableTransactionManagement
	static class TxConfig {
		@Bean
		PlatformTransactionManager transactionManager() {
			return new AbstractPlatformTransactionManager() {
				@Override
				protected Object doGetTransaction() {
					return new Object();
				}
				@Override
				protected void doBegin(Object transaction, TransactionDefinition definition) {
				}
				@Override
				protected void doCommit(DefaultTransactionStatus status) {
				}
				@Override
				protected void doRollback(DefaultTransactionStatus status) {
				}
			};
		}
	}
	
	@Autowired
	private ApplicationEventPublisher publisher;
	@Autowired
	private PlatformTransactionManager transactionManager;
	
	@MockitoBean
	@Qualifier("operationServiceAlias")
	private OperationService operationService;
	@Autowired
	private OperationListener listener;
	
	@BeforeAll
	void prepare() {
		ReflectionTestUtils.setField(listener, "operationService", operationService);
	}

	@Test
	void test() {
		new TransactionTemplate(transactionManager).executeWithoutResult(status ->
				publisher.publishEvent(new OperationEvent(this, new Operation()))
		);
		
		doNothing().when(operationService).save(any(Operation.class));
		verify(operationService).save(any(Operation.class));
	}

}
