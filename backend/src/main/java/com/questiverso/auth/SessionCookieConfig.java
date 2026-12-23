package com.questiverso.auth;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.session.autoconfigure.DefaultCookieSerializerCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class SessionCookieConfig {

	@Bean
	DefaultCookieSerializerCustomizer sessionCookieDomain(@Value("${questiverso.session.cookie-domain:}") String domain) {
		String value = domain.trim();
		return serializer -> {
			if (!value.isEmpty()) {
				serializer.setDomainName(value);
			}
		};
	}

}
