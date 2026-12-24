package com.github.irybov.database.dao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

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
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.jdbc.Sql;

import com.github.irybov.database.PostgreSQLContainerInitializer;
import com.github.irybov.database.common.Action;
import com.github.irybov.database.common.InvalidSortFieldException;
import com.github.irybov.database.config.ModuleConfig;
import com.github.irybov.database.entity.Operation;
import com.github.irybov.database.page.OperationPage;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Sql("/test-operations-h2.sql")
@DataJpaTest
@Import(OperationDAO.class)
@ContextConfiguration(classes = ModuleConfig.class, initializers = PostgreSQLContainerInitializer.class)
class OperationDAOTest {

    @PersistenceContext
    private EntityManager entityManager;

    @Autowired
    private OperationDAO operationDAO;

    @ParameterizedTest
    @CsvSource({"1, 3", "2, 2", "3, 3", "4, 0"})
    void test_getAll(int id, int quantity) {
        Comparator<Operation> compareById = Comparator.comparing(Operation::getId).reversed();

        List<Operation> operations = operationDAO.getAll(id);

        assertThat(operations)
                .hasSize(quantity)
                .isSortedAccordingTo(compareById);
    }

    @ParameterizedTest
    @MethodSource("params")
    void test_getPage(int id, String action, Double minval, Double maxval,
                      OffsetDateTime mindate, OffsetDateTime maxdate, int quantity) {

        OperationPage page = new OperationPage();
        Pageable pageable = PageRequest.of(page.getPageNumber(), page.getPageSize(), page.getSortDirection(), page.getSortBy());

        Page<Operation> resultPage = operationDAO.getPage(id, action, minval, maxval, mindate, maxdate, pageable);

        assertThat(resultPage.getContent()).hasSize(quantity);
        assertThat(resultPage.getTotalElements()).isEqualTo(quantity);
    }

    @Test
    void test_getPage_sortingAndFallback() {
        // 1. Test default fallback sort (createdAt desc, id desc) when unsorted
        Pageable unsorted = PageRequest.of(0, 10);
        Page<Operation> defaultSortedPage = operationDAO.getPage(0, null, null, null, null, null, unsorted);

        assertThat(defaultSortedPage.getContent())
                .isNotEmpty()
                .isSortedAccordingTo(Comparator.comparing(Operation::getCreatedAt)
                        .thenComparing(Operation::getId).reversed());

        // 2. Test explicit valid sort via ALLOWED_SORT_FIELDS
        Pageable sortedByAmountAsc = PageRequest.of(0, 10, Sort.by("amount").ascending());
        Page<Operation> amountSortedPage = operationDAO.getPage(0, null, null, null, null, null, sortedByAmountAsc);

        assertThat(amountSortedPage.getContent())
                .isSortedAccordingTo(Comparator.comparing(Operation::getAmount));

        // 3. Test invalid sort field rejection
        Pageable invalidSort = PageRequest.of(0, 10, Sort.by("invalidField").ascending());
        assertThatThrownBy(() -> operationDAO.getPage(0, null, null, null, null, null, invalidSort))
                .isInstanceOf(InvalidSortFieldException.class);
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
    void test_persist() {
        Operation operation = Operation.builder()
                .amount(0.00)
                .action(Action.EXTERNAL.name().toLowerCase())
                .currency("SEA")
                .createdAt(OffsetDateTime.now())
                .bank("Demo")
                .build();

        entityManager.persist(operation);
        entityManager.flush();

        assertThat(operation.getId()).isNotNull().isPositive();
        assertThat(operation.getCurrency()).isEqualTo("SEA");
        assertThat(operation.getBank()).isEqualTo("Demo");
    }
}

