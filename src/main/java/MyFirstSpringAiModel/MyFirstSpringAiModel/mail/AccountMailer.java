package MyFirstSpringAiModel.MyFirstSpringAiModel.mail;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

import org.springframework.stereotype.Component;

import MyFirstSpringAiModel.MyFirstSpringAiModel.config.AccountMailProperties;

/** Writes the account emails; delivery is delegated to an {@link EmailSender}. */
@Component
public class AccountMailer {

	private final EmailSender sender;
	private final AccountMailProperties props;

	public AccountMailer(EmailSender sender, AccountMailProperties props) {
		this.sender = sender;
		this.props = props;
	}

	public void sendVerificationLink(String to, String token) {
		String base = props.frontendUrl().replaceAll("/+$", "");
		String link = base + "/verify-email?token=" + URLEncoder.encode(token, StandardCharsets.UTF_8);
		sender.send(to, "Verify your email address", """
				Welcome!

				Please confirm your email address by opening this link (valid for %d hours):

				%s

				If you did not create an account, you can ignore this email.
				""".formatted(props.verificationTtlHours(), link));
	}

	public void sendPasswordResetCode(String to, String otp) {
		sender.send(to, "Your password reset code", """
				Your password reset code is:

				%s

				It is valid for %d minutes and can be used once. If you did not ask to reset your password,
				you can ignore this email; your password has not been changed.
				""".formatted(otp, props.otpTtlMinutes()));
	}
}
