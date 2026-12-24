package com.github.irybov.database.jpa;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.OffsetDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.jdbc.Sql;

import com.github.irybov.database.PostgreSQLContainerInitializer;
import com.github.irybov.database.common.Action;
import com.github.irybov.database.common.QPredicate;
import com.github.irybov.database.config.ModuleConfig;
import com.github.irybov.database.entity.Operation;
import com.github.irybov.database.entity.QOperation;
import com.github.irybov.database.page.OperationPage;
import com.querydsl.core.types.ExpressionUtils;
import com.querydsl.core.types.Predicate;

@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Sql("/test-operations-h2.sql")
@DataJpaTest
@ContextConfiguration(classes = ModuleConfig.class, initializers = PostgreSQLContainerInitializer.class)
class OperationJPATest {
	
	@Autowired
	private OperationJPA operationJPA;

	@ParameterizedTest
	@CsvSource({"1, 1, 3", "2, 2, 2", "3, 3, 3"})
	void test_findBySenderOrRecipientOrderByIdDesc(int sender, int recipient, int quantity) {
		
	    Comparator<Operation> compareById = Comparator.comparing(Operation::getId).reversed();	
		List<Operation> operations =
				operationJPA.findBySenderOrRecipientOrderByIdDesc(sender, recipient);
		assertThat(operations.size()).isEqualTo(quantity);
		assertThat(operations).isSortedAccordingTo((compareById));
	}
	
	@ParameterizedTest
	@MethodSource("params")
	void test_findAllBySpecs(int id, String action, Double minval, Double maxval,
			OffsetDateTime mindate, OffsetDateTime maxdate, int quantity) {
		
		OperationPage page = new OperationPage();
		Pageable pageable = PageRequest.of(page.getPageNumber(), page.getPageSize(), page.getSortDirection(), page.getSortBy());
		
		Predicate or = QPredicate.builder()
				.add(id, QOperation.operation.sender::eq)
				.add(id, QOperation.operation.recipient::eq)
				.buildOr();
		Predicate and = QPredicate.builder()
				.add(action, QOperation.operation.action::like)
				.add(minval, QOperation.operation.amount::goe)
				.add(maxval, QOperation.operation.amount::loe)
				.add(mindate, QOperation.operation.createdAt::goe)
				.add(maxdate, QOperation.operation.createdAt::loe)
				.buildAnd();
		Predicate where = ExpressionUtils.allOf(or, and);
		
		Page<Operation> resultPage = operationJPA.findAll(where, pageable);
		
		assertThat(resultPage.getContent().size()).isEqualTo(quantity);
	}
	private static Stream<Arguments> params() {
		return Stream.of(
				Arguments.of(1, "deposit", 100.00, 700.00,
						OffsetDateTime.now().minusDays(1L), OffsetDateTime.now().plusDays(1L), 1),
				Arguments.of(2, "transfer", 200.00, 900.00,
						OffsetDateTime.now().minusDays(1L), OffsetDateTime.now().plusDays(1L), 2),
				Arguments.of(3, null, null, null, 
						OffsetDateTime.now().minusDays(1L), OffsetDateTime.now().plusDays(1L), 3),
				Arguments.of(3, null, 500.00, null, null, null, 2),
				Arguments.of(3, null, null, 700.00, null, null, 2),
				Arguments.of(0, null, null, null, OffsetDateTime.now().plusDays(1L), null, 0),
				Arguments.of(0, null, null, null, null, OffsetDateTime.now().minusDays(1L), 0),
				Arguments.of(0, null, null, null, null, null, 4)
			);
	}
	
	@Test
	void test_saveAndFlush() {
		
		Operation.OperationBuilder builder = Operation.builder();
		Operation operation = builder
			.amount(0.00)
			.action(Action.EXTERNAL.name().toLowerCase())
			.currency("SEA")
			.createdAt(OffsetDateTime.now())
			.bank("Demo")
			.build();
		
		Operation entity = operationJPA.saveAndFlush(operation);
		assertThat(entity.getId()).isNotNull().isPositive();
	}
	
}
