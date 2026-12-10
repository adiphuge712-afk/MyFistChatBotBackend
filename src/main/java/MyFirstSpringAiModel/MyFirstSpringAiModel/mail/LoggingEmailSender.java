package MyFirstSpringAiModel.MyFirstSpringAiModel.mail;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Development stand-in used when app.mail.enabled=false: nothing is sent, the message is written to the log so
 * you can copy the verification link or code. Never use in production, the log would contain the secrets.
 */
@Component
@ConditionalOnProperty(name = "app.mail.enabled", havingValue = "false")
public class LoggingEmailSender implements EmailSender {

	private static final Logger log = LoggerFactory.getLogger(LoggingEmailSender.class);

	public LoggingEmailSender() {
		log.warn("app.mail.enabled=false: emails are NOT sent, they are only written to this log (development only)");
	}

	@Override
	public void send(String to, String subject, String body) {
		log.info("[mail disabled] To: {} | Subject: {}\n{}", to, subject, body);
	}
}
