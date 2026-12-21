package com.questiverso.mail;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;

@Component
class EmailTemplates {

	private final String siteUrl;

	EmailTemplates(@Value("${questiverso.site-url}") String siteUrl) {
		this.siteUrl = siteUrl.endsWith("/") ? siteUrl.substring(0, siteUrl.length() - 1) : siteUrl;
	}

	Mail confirmEmail(String to, String name, String token) {
		String link = siteUrl + "/confirmar-email?codigo=" + encode(token);
		return compose(to, "Confirme seu e-mail no QuestiVerso", name,
				"Falta só um passo para você publicar quests e respostas: confirmar que este e-mail é seu.",
				"Confirmar meu e-mail", link,
				"O link vale por 24 horas. Se você não criou uma conta no QuestiVerso, ignore este e-mail.");
	}

	Mail resetPassword(String to, String name, String token) {
		String link = siteUrl + "/nova-senha?codigo=" + encode(token);
		return compose(to, "Crie uma nova senha no QuestiVerso", name,
				"Recebemos um pedido para trocar a senha da sua conta.", "Criar nova senha", link,
				"O link vale por 1 hora e funciona uma vez. Se não foi você, ignore este e-mail: sua senha continua a mesma.");
	}

	Mail guardianConsent(String to, String guardianName, String childName, String token) {
		String link = siteUrl + "/autorizar?codigo=" + encode(token);
		return compose(to, childName + " pediu sua autorização no QuestiVerso", guardianName,
				childName + " criou uma conta no QuestiVerso, uma rede para conversar sobre grandes perguntas, e indicou você como responsável."
						+ " A conta fica privada e não publica nada até você autorizar. Para autorizar, você entra com a sua própria conta"
						+ " (ou cria uma), confirma a sua idade e passa a acompanhar a conta no painel do responsável, onde define"
						+ " limites de tempo, horário de descanso e quem pode seguir.",
				"Ver e autorizar", link,
				"O link vale por 7 dias. Na mesma página você pode recusar."
						+ " Se você não conhece este pedido, ignore este e-mail: a conta continua sem publicar.");
	}

	Mail passwordChanged(String to, String name) {
		return compose(to, "Sua senha do QuestiVerso foi trocada", name,
				"A senha da sua conta acabou de ser trocada, e as outras sessões foram encerradas.",
				"Entrar no QuestiVerso", siteUrl + "/entrar",
				"Se não foi você, peça uma nova senha agora em " + siteUrl + "/esqueci-a-senha e avise a moderação.");
	}

	private Mail compose(String to, String subject, String name, String intro, String action, String link,
			String footnote) {
		String text = """
				Olá, %s!

				%s

				%s: %s

				%s

				QuestiVerso
				""".formatted(name, intro, action, link, footnote);
		String html = """
				<!DOCTYPE html>
				<html lang="pt-BR">
				<body style="margin:0;padding:0;background:#0e0f14;">
				<table role="presentation" width="100%%" cellpadding="0" cellspacing="0" style="background:#0e0f14;padding:32px 16px;">
				<tr><td align="center">
				<table role="presentation" width="100%%" cellpadding="0" cellspacing="0" style="max-width:520px;background:#171922;border-radius:12px;padding:32px;font-family:Arial,Helvetica,sans-serif;color:#eceae3;">
				<tr><td style="font-size:20px;font-weight:bold;padding-bottom:24px;">questi<span style="color:#f2b544;">verso</span></td></tr>
				<tr><td style="font-size:16px;line-height:1.6;padding-bottom:8px;">Olá, %s!</td></tr>
				<tr><td style="font-size:16px;line-height:1.6;padding-bottom:24px;">%s</td></tr>
				<tr><td style="padding-bottom:24px;"><a href="%s" style="display:inline-block;background:#f2b544;color:#1d1405;text-decoration:none;font-weight:bold;padding:12px 22px;border-radius:32px;">%s</a></td></tr>
				<tr><td style="font-size:13px;line-height:1.6;color:#9a9ca8;padding-bottom:8px;">Se o botão não funcionar, copie este endereço no navegador:<br><a href="%s" style="color:#7cc4e8;word-break:break-all;">%s</a></td></tr>
				<tr><td style="font-size:13px;line-height:1.6;color:#9a9ca8;">%s</td></tr>
				</table>
				</td></tr>
				</table>
				</body>
				</html>
				""".formatted(escape(name), escape(intro), escape(link), escape(action), escape(link), escape(link),
				escape(footnote));
		return new Mail(to, subject, text, html);
	}

	private static String escape(String value) {
		return HtmlUtils.htmlEscape(value, StandardCharsets.UTF_8.name());
	}

	private static String encode(String token) {
		return URLEncoder.encode(token, StandardCharsets.UTF_8);
	}

}
