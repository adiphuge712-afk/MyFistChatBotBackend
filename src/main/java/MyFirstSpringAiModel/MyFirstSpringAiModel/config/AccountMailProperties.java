package MyFirstSpringAiModel.MyFirstSpringAiModel.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param from                  sender address shown to the user
 * @param frontendUrl           public address of the web app; verification links point here
 * @param verificationTtlHours  how long an email verification link works
 * @param otpTtlMinutes         how long a password-reset code works
 * @param otpMaxAttempts        wrong guesses allowed per password-reset code
 * @param resendCooldownSeconds minimum time between two emails of the same kind to one account
 */
@ConfigurationProperties(prefix = "app.mail")
public record AccountMailProperties(String from, String frontendUrl, int verificationTtlHours, int otpTtlMinutes,
		int otpMaxAttempts, int resendCooldownSeconds) {
}
