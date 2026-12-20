package com.questiverso;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;

@Configuration(proxyBeanMethods = false)
class E2eSecurityConfig {

	@Bean
	@Order(1)
	SecurityFilterChain e2eMail(HttpSecurity http) throws Exception {
		return http.securityMatcher("/api/e2e/mail")
			.authorizeHttpRequests(requests -> requests.anyRequest().permitAll())
			.build();
	}

}
