package com.github.irybov.web.config;

import org.springdoc.webmvc.ui.SwaggerIndexTransformer;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurationSupport;

import lombok.RequiredArgsConstructor;

@Configuration
@RequiredArgsConstructor
public class WebMvcConfig extends WebMvcConfigurationSupport {

    private final SwaggerIndexTransformer swaggerIndexTransformer;

    final String[] swaggerLocations = {"/dox/swagger-ui*/**"};

    @Override
    protected void addResourceHandlers (ResourceHandlerRegistry registry) {
        registry.addResourceHandler(swaggerLocations)
                .addResourceLocations("classpath:/META-INF/resources/webjars/")
                .resourceChain(false)
                .addTransformer(swaggerIndexTransformer);

                super.addResourceHandlers(registry);
    }
}