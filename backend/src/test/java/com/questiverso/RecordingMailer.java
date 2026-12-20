package com.questiverso;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

import com.questiverso.mail.Mail;
import com.questiverso.mail.Mailer;

@Component
@Primary
public class RecordingMailer implements Mailer {

	private static final Pattern CODE = Pattern.compile("codigo=([A-Za-z0-9_%-]+)");

	private final List<Mail> sent = new CopyOnWriteArrayList<>();

	@Override
	public void send(Mail mail) {
		sent.add(mail);
	}

	public Optional<Mail> last(String to) {
		return sent.reversed().stream().filter(mail -> mail.to().equalsIgnoreCase(to)).findFirst();
	}

	public List<Mail> to(String to) {
		return sent.stream().filter(mail -> mail.to().equalsIgnoreCase(to)).toList();
	}

	public Optional<String> lastCode(String to) {
		return last(to).map(mail -> {
			Matcher matcher = CODE.matcher(mail.text());
			return matcher.find() ? matcher.group(1) : null;
		});
	}

}
