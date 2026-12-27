package com.github.irybov.database.dao;

import java.time.OffsetDateTime;
import java.util.List;

import org.springframework.stereotype.Repository;

import com.github.irybov.database.entity.Login;
import com.github.irybov.database.entity.LoginFailure;
import com.github.irybov.database.entity.LoginSuccess;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

@Repository
public class LoginDAO {
	
	@PersistenceContext
	private EntityManager entityManager;
	
	public Login saveLogin(Login login) {
		entityManager.persist(login);
		entityManager.flush();
//		Long id = (Long) entityManager.unwrap(Session.class).save(login);
		if(login instanceof LoginSuccess) return null;
		Long id = login.getId();
		return entityManager.find(LoginFailure.class, id);
	}

	public List<LoginFailure> getByTime(int id, OffsetDateTime createdAt) {
		return entityManager.createQuery
	("SELECT l FROM LoginFailure l WHERE l.account.id=:id AND l.createdAt>:createdAt AND l.event='failure'",
						LoginFailure.class)
				.setParameter("id", id)
				.setParameter("createdAt", createdAt)
				.getResultList();
	}
	
}
