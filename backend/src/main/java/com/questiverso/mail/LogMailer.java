package com.questiverso.mail;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

class LogMailer implements Mailer {

	private static final Logger log = LoggerFactory.getLogger(LogMailer.class);

	private final boolean showContent;

	LogMailer(boolean showContent) {
		this.showContent = showContent;
	}

	@Override
	public void send(Mail mail) {
		if (showContent) {
			log.info("Email not sent (no RESEND_API_KEY). Subject: {}\n{}", mail.subject(), mail.text());
		}
		else {
			log.warn("Email not sent (no RESEND_API_KEY). Subject: {}", mail.subject());
		}
	}

}
