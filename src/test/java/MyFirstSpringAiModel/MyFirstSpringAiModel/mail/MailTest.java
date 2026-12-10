package MyFirstSpringAiModel.MyFirstSpringAiModel.mail;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.net.ServerSocket;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mail.javamail.JavaMailSenderImpl;

import com.icegreen.greenmail.util.GreenMail;
import com.icegreen.greenmail.util.GreenMailUtil;
import com.icegreen.greenmail.util.ServerSetup;

import MyFirstSpringAiModel.MyFirstSpringAiModel.config.AccountMailProperties;
import jakarta.mail.internet.MimeMessage;

class MailTest {

	private final AccountMailProperties props = new AccountMailProperties("no-reply@chat.test", "https://chat.example.com/", 24, 10, 5, 60);

	private static int freePort() throws Exception {
		try (ServerSocket s = new ServerSocket(0)) {
			return s.getLocalPort();
		}
	}

	private JavaMailSenderImpl mailSenderFor(int port) {
		JavaMailSenderImpl sender = new JavaMailSenderImpl();
		sender.setHost("127.0.0.1");
		sender.setPort(port);
		sender.getJavaMailProperties().put("mail.smtp.connectiontimeout", "2000");
		sender.getJavaMailProperties().put("mail.smtp.timeout", "2000");
		return sender;
	}

	/** Uses the real SMTP code path against an in-process server: nothing leaves this machine. */
	@Test
	void smtpSenderDeliversARealSmtpMessage() throws Exception {
		int port = freePort();
		GreenMail smtp = new GreenMail(new ServerSetup(port, "127.0.0.1", "smtp"));
		smtp.start();
		try {
			new SmtpEmailSender(mailSenderFor(port), props, "127.0.0.1").send("user@example.com", "Hello", "Body text");

			assertTrue(smtp.waitForIncomingEmail(5000, 1));
			MimeMessage received = smtp.getReceivedMessages()[0];
			assertEquals("Hello", received.getSubject());
			assertEquals("user@example.com", received.getAllRecipients()[0].toString());
			assertEquals("no-reply@chat.test", received.getFrom()[0].toString());
			assertTrue(GreenMailUtil.getBody(received).contains("Body text"));
		} finally {
			smtp.stop();
		}
	}

	@Test
	void anUnreachableMailServerNeverBreaksTheCaller() throws Exception {
		SmtpEmailSender sender = new SmtpEmailSender(mailSenderFor(freePort()), props, "127.0.0.1");

		assertDoesNotThrow(() -> sender.send("user@example.com", "s", "b"));
	}

	@Test
	void smtpSenderRefusesToStartWithoutAHost() {
		assertThrows(IllegalStateException.class, () -> new SmtpEmailSender(new JavaMailSenderImpl(), props, ""));
	}

	@Test
	void addressesAreMaskedInLogs() {
		assertEquals("a***@example.com", SmtpEmailSender.mask("alice@example.com"));
	}

	@Test
	void verificationEmailContainsTheFrontendLinkWithoutADoubleSlash() {
		EmailSender sender = mock(EmailSender.class);

		new AccountMailer(sender, props).sendVerificationLink("u@example.com", "abc-123");

		ArgumentCaptor<String> body = ArgumentCaptor.forClass(String.class);
		verify(sender).send(eq("u@example.com"), any(), body.capture());
		assertTrue(body.getValue().contains("https://chat.example.com/verify-email?token=abc-123"));
		assertTrue(body.getValue().contains("24 hours"));
	}

	@Test
	void resetEmailContainsTheCodeAndItsLifetime() {
		EmailSender sender = mock(EmailSender.class);

		new AccountMailer(sender, props).sendPasswordResetCode("u@example.com", "042917");

		ArgumentCaptor<String> body = ArgumentCaptor.forClass(String.class);
		verify(sender).send(eq("u@example.com"), any(), body.capture());
		assertTrue(body.getValue().contains("042917"));
		assertTrue(body.getValue().contains("10 minutes"));
	}
}
