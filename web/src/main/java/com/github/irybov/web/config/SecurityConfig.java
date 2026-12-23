package com.github.irybov.web.config;

import static org.springframework.security.config.Customizer.withDefaults;

import java.util.Arrays;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.authentication.builders.AuthenticationManagerBuilder;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.authentication.configurers.provisioning.InMemoryUserDetailsManagerConfigurer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configuration.WebSecurityCustomizer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import com.github.irybov.web.security.JWTFilter;
import com.github.irybov.web.security.OTPFilter;

@EnableWebSecurity
@Configuration
public class SecurityConfig {

	@Value("${server.address}")
	private String uri;
	@Value("${server.port}")
	private int port;
//	@Value("${management.server.port}")
//	private int m_port;
	@Value("${external.payment-service}")
	private String externalURL;
	
    @Value("${REMOTE_USER}")
    private String user;
    @Value("${REMOTE_PASSWORD}")
    private String password;

	@Autowired
	private JWTFilter jwtFilter;
//	@Autowired
//	private OTPFilter otpFilter;
	private final PasswordEncoder passwordEncoder;
	private final UserDetailsService accountDetailsService;
	public SecurityConfig(PasswordEncoder passwordEncoder, UserDetailsService accountDetailsService) {
		this.passwordEncoder = passwordEncoder;
		this.accountDetailsService = accountDetailsService;
	}
	
    private static final String[] WHITE_LIST_URLS = {
    		"/login", 
    		"/register", 
    		"/activate/*", 
			"/bills/external"
    };
    private static final String[] SHARED_LIST_URLS = {
    		"/token", 
    		"/bills/*", 
    		"/accounts/{phone}"
    };
    private static final String[] ADMINS_LIST_URLS = {
			"/control", 
    		"/accounts/{phone}/search", 
    		"/accounts/{id}/status", 
    		"/accounts", 
    		"/bills/{id}/status", 
			"/operations/{id}/*" 
    };
	
//	@Bean
//	public AuthenticationManager authManager(HttpSecurity http) throws Exception {
	@Autowired
	public void configureGlobal(AuthenticationManagerBuilder auth) throws Exception {
		
//		AuthenticationManagerBuilder auth = http.getSharedObject(AuthenticationManagerBuilder.class);
		
		DaoAuthenticationProvider dao = new DaoAuthenticationProvider(accountDetailsService);
//		dao.setUserDetailsService(accountDetailsService);
		dao.setPasswordEncoder(passwordEncoder);
		
        UserDetails remote = User.builder()
                .username(user)
                .password(passwordEncoder.encode(password))
                .roles("REMOTE")
                .build();
        
//		auth.inMemoryAuthentication()
        inMemoryConfigurer()
			.withUser(remote)
			.passwordEncoder(passwordEncoder)
			.configure(auth);
        
		auth.authenticationProvider(dao);
			 
//	    return auth.build();
	}

	private InMemoryUserDetailsManagerConfigurer<AuthenticationManagerBuilder> inMemoryConfigurer() {
		return new InMemoryUserDetailsManagerConfigurer<>();
	}
	
    @Bean
    public AuthenticationManager authenticationManager(
    		AuthenticationConfiguration authenticationConfiguration) throws Exception {
        return authenticationConfiguration.getAuthenticationManager();
    }
    
	@Bean
    public WebSecurityCustomizer webSecurityCustomizer() {
        return (web) -> web.ignoring().requestMatchers("/error");
    }
	
	@Bean
	@Order(1)
	public SecurityFilterChain actuatorChain(HttpSecurity http) throws Exception {

        http
			.securityMatcher("/actuator/**")
			.csrf(csrf -> csrf.disable())
			.sessionManagement(management -> management
					.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
			.authorizeHttpRequests(requests -> requests
					.requestMatchers("/actuator/**").hasRole("REMOTE")
					.anyRequest().authenticated())
			.httpBasic(withDefaults());
		return http.build();
	}

	@Bean
	@Order(2)
	public SecurityFilterChain swaggerChain(HttpSecurity http) throws Exception {

        http
			.securityMatcher("/dox/**", "/swagger-ui/*")		
			.csrf(csrf -> csrf.disable())
			.sessionManagement(management -> management
					.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
			.authorizeHttpRequests(requests -> requests
					.requestMatchers("/dox/**", "/swagger-ui/*").hasRole("ADMIN")
					.anyRequest().authenticated())
			.httpBasic(withDefaults());
		return http.build();
	}

	@Bean
	@Order(3)
	public SecurityFilterChain h2ConsoleChain(HttpSecurity http) throws Exception {
		
		http
//			.securityMatcher(PathRequest.toH2Console())
			.securityMatcher("/h2-console/**")
			.authorizeHttpRequests(auth -> auth.anyRequest().hasRole("ADMIN"))
//			.csrf(csrf -> csrf.ignoringRequestMatchers(PathRequest.toH2Console()))
			.csrf(csrf -> csrf.ignoringRequestMatchers("/h2-console/**"))
			.headers(headers -> headers.frameOptions(frame -> frame.sameOrigin()));
		return http.build();
	}
	
    @Bean
    @Order(4)
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {

        http
//			.cors(Customizer.withDefaults())
//			.cors().configurationSource(corsConfigurationSource())
//				.and()
			.csrf(csrf -> csrf.disable())
//			.authenticationManager(authManager)
			.sessionManagement(management -> management
					.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
			.authorizeHttpRequests(requests -> requests
					.requestMatchers(WHITE_LIST_URLS).permitAll()
					.requestMatchers(SHARED_LIST_URLS).hasAnyRole("ADMIN", "CLIENT")
					.requestMatchers(ADMINS_LIST_URLS).hasRole("ADMIN")
					.anyRequest().authenticated())
					.addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class)
					.addFilterAfter(otpFilter(), UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }
    
    @Bean
    public OTPFilter otpFilter() {
    	return new OTPFilter();
    }
	
/*    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/**")
                .allowedOrigins("http://" + uri + ":" + port)
                .allowedMethods("*");
    }*/
	
    @Bean
    public CorsConfigurationSource corsConfigurationSource() {

		UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();

		CorsConfiguration external = new CorsConfiguration();
		external.setAllowedOrigins(Arrays.asList(externalURL));
//		configuration.setAllowedOriginPatterns(Arrays.asList("http://" + uri +":" + port));
		external.setAllowedMethods(Arrays.asList(RequestMethod.OPTIONS.name(), RequestMethod.POST.name()));
		external.setAllowCredentials(false);
		external.setExposedHeaders(Arrays.asList("*"));
//		configuration.setMaxAge(1800L);
		external.setAllowedHeaders(Arrays.asList("*"));
		source.registerCorsConfiguration("/bills/external", external);

		CorsConfiguration activation = new CorsConfiguration();
		activation.setAllowedOrigins(Arrays.asList("*"));
//		configuration.setAllowedOriginPatterns(Arrays.asList("http://" + uri +":" + port));
		activation.setAllowedMethods(Arrays.asList(RequestMethod.GET.name()));
		activation.setAllowCredentials(false);
		activation.setExposedHeaders(Arrays.asList("*"));
//		configuration.setMaxAge(1800L);
		activation.setAllowedHeaders(Arrays.asList("*"));
	    source.registerCorsConfiguration("/activate/*", activation);

		CorsConfiguration internal = new CorsConfiguration();
	 	internal.setAllowedOrigins(Arrays.asList("http://" + uri + ":" + "[*]"));
//		configuration.setAllowedOriginPatterns(Arrays.asList("http://" + uri +":" + port));
	 	internal.setAllowedMethods(Arrays.asList("*"));
	 	internal.setAllowCredentials(true);
	 	internal.setExposedHeaders(Arrays.asList("*"));
//		configuration.setMaxAge(1800L);
	 	internal.setAllowedHeaders(Arrays.asList("*"));
		source.registerCorsConfiguration("/**", internal);

		return source;
    }
/*    
    @Bean
    public CorsFilter corsFilter() {
        return new CorsFilter(corsConfigurationSource());
    }
*/
//    @Bean
    public WebMvcConfigurer corsConfigurer() {
        return new WebMvcConfigurer() {
            @Override
            public void addCorsMappings(CorsRegistry registry) {
            	
        		registry.addMapping("/bills/external")
				.allowedOrigins(externalURL)
//				.allowedOriginPatterns("http://localhost:[4567]")
				.allowedMethods(RequestMethod.OPTIONS.name(), RequestMethod.POST.name())
				.allowedHeaders("*")
				.exposedHeaders("*")
//				.maxAge(1800L)
				.allowCredentials(false);

        		registry.addMapping("/activate/*")
				.allowedOrigins("*")
				.allowedMethods(RequestMethod.GET.name())
				.allowedHeaders("*")
				.exposedHeaders("*")
//				.maxAge(1800L)
				.allowCredentials(false);
        		
        		registry.addMapping("/**")
				.allowedOriginPatterns("http://" + uri + ":" + "[*]")
				.allowedMethods("*")
				.allowedHeaders("*")
				.exposedHeaders("*")
//				.maxAge(1800L)
				.allowCredentials(true);
            }
        };
    }

}
