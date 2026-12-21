package com.questiverso.guardian;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class AgeVerifierConfig {

	@Bean
	AgeVerifier ageVerifier(@Value("${questiverso.age-verification.provider:none}") String provider) {
		return switch (provider) {
			case "test" -> new TestAgeVerifier();
			case "none", "" -> new UnavailableAgeVerifier();
			default -> throw new IllegalStateException("Unknown age verification provider: " + provider
					+ ". Write an AgeVerifier for it in the guardian package.");
		};
	}

}
