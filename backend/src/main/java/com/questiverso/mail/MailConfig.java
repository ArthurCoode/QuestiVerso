package com.questiverso.mail;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class MailConfig {

	@Bean
	Mailer mailer(@Value("${questiverso.mail.resend-api-key:}") String apiKey,
			@Value("${questiverso.mail.from}") String from,
			@Value("${questiverso.mail.log-content:true}") boolean logContent) {
		return apiKey.isBlank() ? new LogMailer(logContent) : new ResendMailer(apiKey, from);
	}

}
