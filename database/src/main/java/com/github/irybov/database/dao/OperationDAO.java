package com.github.irybov.database.dao;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.support.PageableExecutionUtils;
import org.springframework.stereotype.Repository;

import com.github.irybov.database.common.InvalidSortFieldException;
import com.github.irybov.database.common.QPredicate;
import com.github.irybov.database.entity.Operation;
import com.github.irybov.database.entity.QOperation;
import com.querydsl.core.types.ExpressionUtils;
import com.querydsl.core.types.OrderSpecifier;
import com.querydsl.core.types.Predicate;
import com.querydsl.core.types.dsl.ComparableExpressionBase;
import com.querydsl.jpa.impl.JPAQueryFactory;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

@Repository
public class OperationDAO {
	
	private static final Map<String, ComparableExpressionBase<?>> ALLOWED_SORT_FIELDS = Map.of(
	        "id", QOperation.operation.id,
	        "action", QOperation.operation.action,
	        "amount", QOperation.operation.amount,
	        "createdAt", QOperation.operation.createdAt,
	        "sender", QOperation.operation.sender,
	        "recipient", QOperation.operation.recipient
	);
	
	@PersistenceContext
	private EntityManager entityManager;
	
	public void save(Operation operation) {
		entityManager.persist(operation);
	}
	
	public Operation getById(long id) {
		return entityManager.find(Operation.class, id);
	}
	
	public List<Operation> getAll(int id) {
		return entityManager.createQuery
				("SELECT o FROM Operation o WHERE o.sender=:id OR o.recipient=:id ORDER BY id DESC",
				Operation.class)
				.setParameter("id", id)					
				.getResultList();
	}
	
	public Page<Operation> getPage(int id, String action, Double minval, Double maxval, 
			OffsetDateTime mindate, OffsetDateTime maxdate, Pageable pageable){
		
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

	    List<OrderSpecifier<?>> orders = new ArrayList<>();
	    for (Sort.Order order : pageable.getSort()) {
	        ComparableExpressionBase<?> path = ALLOWED_SORT_FIELDS.get(order.getProperty());
	        if (path == null) {
	            throw new InvalidSortFieldException("Unsupported sort field: " + order.getProperty());
	        }
	        orders.add(order.isAscending() ? path.asc() : path.desc());
	    }

	    if (orders.isEmpty()) {
	        orders.add(QOperation.operation.createdAt.desc());
	        orders.add(QOperation.operation.id.desc());
	    }

	    List<Operation> operations = new JPAQueryFactory(entityManager)
	            .selectFrom(QOperation.operation)
	            .where(where)
	            .orderBy(orders.toArray(new OrderSpecifier<?>[0]))
	            .limit(pageable.getPageSize())
	            .offset(pageable.getOffset())
	            .fetch();

	    return PageableExecutionUtils.getPage(operations, pageable, () -> {
	        Long total = new JPAQueryFactory(entityManager)
	                .select(QOperation.operation.count())
	                .from(QOperation.operation)
	                .where(where)
	                .fetchOne();
	        return total != null ? total : 0L;
	    });
	}
	
}
