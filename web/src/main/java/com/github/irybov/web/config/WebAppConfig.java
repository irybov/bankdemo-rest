package com.github.irybov.web.config;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Executor;

import javax.sql.DataSource;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.jdbc.DataSourceBuilder;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.task.DelegatingSecurityContextAsyncTaskExecutor;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;
import org.springframework.web.client.DefaultResponseErrorHandler;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestTemplate;

import com.github.irybov.service.service.AccountService;
import com.github.irybov.service.service.BillService;
import com.github.irybov.service.service.OperationService;
import com.github.irybov.web.validation.AccountValidator;

import jakarta.validation.Validator;

@EnableScheduling
@Configuration
@ComponentScan(basePackages = "com.github.irybov.web.config")
public class WebAppConfig {

    @Value("${external.payment-service}")
	private String externalURL;

    @Autowired
    private ApplicationContext context;
	
/*	@ConfigurationProperties(prefix = "spring.datasource")
	@Bean
	@Primary
	public DataSource datasource() {
		return DataSourceBuilder.create().build();
	}*/

    @Bean
    @Primary
    public Validator localValidatorFactoryBean() {
        return new LocalValidatorFactoryBean();
    }

    @Bean
    public RestClient restClient(RestClient.Builder builder) {
        return builder
                .baseUrl(externalURL)
                .defaultStatusHandler(HttpStatusCode::isError, (request, response) -> {})
                .build();
    }

    @Bean
    public AccountService accountServiceAlias(@Value("accountService"+"${bean.service-impl}")
    String qualifier) {
        return (AccountService) context.getBean(qualifier);
    }
    @Bean
    public BillService billServiceAlias(@Value("billService"+"${bean.service-impl}")
    String qualifier) {
        return (BillService) context.getBean(qualifier);
    }
    @Bean
    public OperationService operationServiceAlias(@Value("operationService"+"${bean.service-impl}")
    String qualifier) {
        return (OperationService) context.getBean(qualifier);
    }    
    
    @Bean
    @Primary
    public AccountValidator beforeCreateAccountValidator() {
        return new AccountValidator();
    }
    
    @Bean
    @Primary
    public Executor asyncExecutor() {
    	final int cores = Runtime.getRuntime().availableProcessors();
    	final ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
    	executor.setCorePoolSize(cores);
        executor.setMaxPoolSize(cores * 5);
        executor.setQueueCapacity(cores * 10);
    	executor.initialize();
    	return new DelegatingSecurityContextAsyncTaskExecutor(executor);
    }
    
    @Bean
    public RestTemplate restTemplate() {
//    	List<HttpMessageConverter<?>> messageConverters = new ArrayList<>();        
//    	MappingJackson2HttpMessageConverter converter = new MappingJackson2HttpMessageConverter();
//    	converter.setSupportedMediaTypes(Collections.singletonList(MediaType.ALL));        
//    	messageConverters.add(converter);  
        return new RestTemplateBuilder()
//        		.messageConverters(messageConverters)
        		.errorHandler(new DefaultResponseErrorHandler() {
                    @Override
                    public void handleError(ClientHttpResponse response) throws IOException {}})
                .build();
    }
    
}
