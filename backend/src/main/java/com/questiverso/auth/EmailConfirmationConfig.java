package com.questiverso.auth;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration(proxyBeanMethods = false)
class EmailConfirmationConfig implements WebMvcConfigurer {

	private final EmailConfirmationGate gate;

	EmailConfirmationConfig(EmailConfirmationGate gate) {
		this.gate = gate;
	}

	@Override
	public void addInterceptors(InterceptorRegistry registry) {
		registry.addInterceptor(gate).addPathPatterns("/api/**");
	}

}
