package com.github.irybov.database;

import org.springframework.boot.test.util.TestPropertyValues;
import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;
import org.testcontainers.containers.PostgreSQLContainer;

public class PostgreSQLContainerInitializer implements ApplicationContextInitializer<ConfigurableApplicationContext> {
	
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:18.6-alpine")
        	.withUsername("postgres")
        	.withPassword("2309")
        	.withInitScript("db/init-schema-pg.sql");
    static {postgres.start();}

	public void initialize(ConfigurableApplicationContext applicationContext) {
        TestPropertyValues.of(
            	"spring.datasource.driver-class-name=" + postgres.getDriverClassName(),
            	"spring.liquibase.driver-class-name=" + postgres.getDriverClassName(),
                "spring.datasource.url=" + postgres.getJdbcUrl(),
                "spring.liquibase.url=" + postgres.getJdbcUrl(),
                "spring.datasource.username=" + postgres.getUsername(),
                "spring.liquibase.user=" + postgres.getUsername(),
                "spring.datasource.password=" + postgres.getPassword(),
                "spring.liquibase.password=" + postgres.getPassword()
        ).applyTo(applicationContext.getEnvironment());		
	}

}
