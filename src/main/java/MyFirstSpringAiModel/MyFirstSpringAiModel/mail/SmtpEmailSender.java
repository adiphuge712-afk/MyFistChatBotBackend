package MyFirstSpringAiModel.MyFirstSpringAiModel.mail;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import MyFirstSpringAiModel.MyFirstSpringAiModel.config.AccountMailProperties;

/**
 * Real SMTP delivery. Runs asynchronously so a slow mail server does not slow the request (and so the response
 * time does not reveal whether an address has an account). Failures are logged, not thrown to the caller.
 */
@Component
@ConditionalOnProperty(name = "app.mail.enabled", havingValue = "true", matchIfMissing = true)
public class SmtpEmailSender implements EmailSender {

	private static final Logger log = LoggerFactory.getLogger(SmtpEmailSender.class);

	private final JavaMailSender mailSender;
	private final String from;

	public SmtpEmailSender(JavaMailSender mailSender, AccountMailProperties props,
			@Value("${spring.mail.host:}") String smtpHost) {
		if (smtpHost == null || smtpHost.isBlank()) {
			throw new IllegalStateException(
					"SMTP_HOST (spring.mail.host) must be set when MAIL_ENABLED=true; set MAIL_ENABLED=false for local development");
		}
		this.mailSender = mailSender;
		this.from = props.from();
	}

	@Async
	@Override
	public void send(String to, String subject, String body) {
		SimpleMailMessage message = new SimpleMailMessage();
		message.setFrom(from);
		message.setTo(to);
		message.setSubject(subject);
		message.setText(body);
		try {
			mailSender.send(message);
		} catch (MailException e) {
			log.error("Could not send email to {}", mask(to), e);
		}
	}

	static String mask(String address) {
		int at = address.indexOf('@');
		return at <= 1 ? "***" : address.charAt(0) + "***" + address.substring(at);
	}
}
