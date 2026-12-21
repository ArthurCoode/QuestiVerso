package com.questiverso.auth;

import java.time.Clock;
import java.util.List;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.web.authentication.logout.HttpStatusReturningLogoutSuccessHandler;
import org.springframework.security.web.authentication.session.ChangeSessionIdAuthenticationStrategy;
import org.springframework.security.web.authentication.session.CompositeSessionAuthenticationStrategy;
import org.springframework.security.web.authentication.session.SessionAuthenticationStrategy;
import org.springframework.security.web.csrf.CsrfAuthenticationStrategy;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.security.web.csrf.HttpSessionCsrfTokenRepository;
import org.springframework.web.servlet.HandlerExceptionResolver;
import com.questiverso.system.MetricsAccess;
import com.questiverso.user.UserRepository;

import jakarta.servlet.DispatcherType;

@Configuration(proxyBeanMethods = false)
class SecurityConfig {
	
	@Bean
	SecurityFilterChain securityFilterChain(
			HttpSecurity http,
			CsrfTokenRepository csrfTokens,
			UserRepository users,
			Clock clock,
			MetricsAccess metricsAccess,
			@Qualifier("handlerExceptionResolver") HandlerExceptionResolver errors
	) throws Exception {

		return http
			.authorizeHttpRequests(requests -> requests
				.dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
				.requestMatchers(MetricsAccess.PATH, MetricsAccess.PATH + "/**").access(metricsAccess)
				.requestMatchers(HttpMethod.GET,
					"/api/auth/csrf", "/api/areas", "/api/quests", "/api/quests/*",
					"/api/quests/*/contributions", "/api/quests/*/links", "/api/quests/*/map",
					"/api/feed", "/api/users", "/api/users/*",
					"/api/users/*/contributions", "/api/users/*/followers",
					"/api/users/*/following", "/api/labs",
					"/api/labs/*", "/api/labs/*/events", "/api/labs/*/socket",
					"/api/quests/*/labs", "/api/media/*", "/api/sitemap", "/api/rituals/**", "/api/auth/registration-rules", "/api/auth/guardian",
					"/api/videos/config", "/api/videos/*", "/api/videos/*/stream", "/api/videos/*/poster", "/api/videos/*/captions",
					"/api/system/health", "/api/system/health/**")
				.permitAll()
				.requestMatchers(HttpMethod.POST,
					"/api/auth/register", "/api/auth/login", "/api/client-errors",
					"/api/auth/email/verify", "/api/auth/password/forgot", "/api/auth/password/reset", "/api/auth/guardian", "/api/age-checks/callback")
				.permitAll()
				.anyRequest().authenticated())
			.csrf(csrf -> csrf.csrfTokenRepository(csrfTokens).ignoringRequestMatchers("/api/age-checks/callback"))
			.logout(logout -> logout
				.logoutUrl("/api/auth/logout")
				.logoutSuccessHandler(
					new HttpStatusReturningLogoutSuccessHandler(HttpStatus.NO_CONTENT)))
			.requestCache(cache -> cache.disable())
			.exceptionHandling(handling -> handling
				.authenticationEntryPoint((request, response, ex) ->
					errors.resolveException(request, response, null, ex))
				.accessDeniedHandler((request, response, ex) ->
					errors.resolveException(request, response, null, ex)))
			.addFilterBefore(
				new ActiveAccountFilter(users, clock),
				AuthorizationFilter.class)
			.build();
	}


	@Bean
	CsrfTokenRepository csrfTokenRepository() {
		return new HttpSessionCsrfTokenRepository();
	}

	@Bean
	SessionAuthenticationStrategy sessionAuthenticationStrategy(CsrfTokenRepository csrfTokens) {
		return new CompositeSessionAuthenticationStrategy(
				List.of(new ChangeSessionIdAuthenticationStrategy(), new CsrfAuthenticationStrategy(csrfTokens)));
	}

	@Bean
	AuthenticationManager authenticationManager(AuthenticationConfiguration configuration) throws Exception {
		return configuration.getAuthenticationManager();
	}

	@Bean
	PasswordEncoder passwordEncoder() {
		return PasswordEncoderFactories.createDelegatingPasswordEncoder();
	}

	@Bean
	Clock clock() {
		return Clock.systemUTC();
	}

}
