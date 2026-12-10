package MyFirstSpringAiModel.MyFirstSpringAiModel.mail;

/** Sends a plain-text email. The rest of the app never depends on how (SMTP, log, ...). */
public interface EmailSender {

	void send(String to, String subject, String body);
}
