package com.questiverso.mail;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Component
public class Emails {

	private static final Logger log = LoggerFactory.getLogger(Emails.class);

	private final Mailer mailer;

	private final EmailTemplates templates;

	Emails(Mailer mailer, EmailTemplates templates) {
		this.mailer = mailer;
		this.templates = templates;
	}

	public void confirmEmail(String to, String name, String token) {
		send(templates.confirmEmail(to, name, token));
	}

	public void resetPassword(String to, String name, String token) {
		send(templates.resetPassword(to, name, token));
	}

	public void guardianConsent(String to, String guardianName, String childName, String token) {
		send(templates.guardianConsent(to, guardianName, childName, token));
	}

	public void passwordChanged(String to, String name) {
		send(templates.passwordChanged(to, name));
	}

	private void send(Mail mail) {
		if (TransactionSynchronizationManager.isSynchronizationActive()) {
			TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
				@Override
				public void afterCommit() {
					deliver(mail);
				}
			});
		}
		else {
			deliver(mail);
		}
	}

	private void deliver(Mail mail) {
		try {
			mailer.send(mail);
		}
		catch (RuntimeException ex) {
			log.error("Could not send the email \"{}\"", mail.subject(), ex);
		}
	}

}
