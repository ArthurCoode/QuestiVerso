package com.questiverso.mail;

import java.time.Duration;
import java.util.List;
import java.util.Map;

import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

class ResendMailer implements Mailer {

	private final RestClient client;

	private final String from;

	ResendMailer(String apiKey, String from) {
		SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
		factory.setConnectTimeout(Duration.ofSeconds(5));
		factory.setReadTimeout(Duration.ofSeconds(10));
		this.client = RestClient.builder()
			.baseUrl("https://api.resend.com")
			.requestFactory(factory)
			.defaultHeader("Authorization", "Bearer " + apiKey)
			.build();
		this.from = from;
	}

	@Override
	public void send(Mail mail) {
		client.post()
			.uri("/emails")
			.contentType(MediaType.APPLICATION_JSON)
			.body(Map.of("from", from, "to", List.of(mail.to()), "subject", mail.subject(), "text", mail.text(), "html",
					mail.html()))
			.retrieve()
			.toBodilessEntity();
	}

}
