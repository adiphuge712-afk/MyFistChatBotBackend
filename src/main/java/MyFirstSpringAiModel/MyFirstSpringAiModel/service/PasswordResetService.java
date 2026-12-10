package MyFirstSpringAiModel.MyFirstSpringAiModel.service;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import MyFirstSpringAiModel.MyFirstSpringAiModel.exception.ApiException;
import MyFirstSpringAiModel.MyFirstSpringAiModel.mail.AccountMailer;
import MyFirstSpringAiModel.MyFirstSpringAiModel.repository.UserRepository;

@Service
public class PasswordResetService {

	static final String INVALID_CODE = "The code is wrong or has expired. Request a new one.";

	private final UserRepository users;
	private final PasswordEncoder encoder;
	private final VerificationCodeService codes;
	private final AccountMailer mailer;

	public PasswordResetService(UserRepository users, PasswordEncoder encoder, VerificationCodeService codes,
			AccountMailer mailer) {
		this.users = users;
		this.encoder = encoder;
		this.codes = codes;
		this.mailer = mailer;
	}

	/** Emails a 6-digit code if the account exists. Says nothing either way, so accounts cannot be discovered. */
	@Transactional
	public void requestCode(String email) {
		users.findByEmail(AuthService.normalize(email)).ifPresent(user ->
				codes.issueOtp(user.getId()).ifPresent(otp -> mailer.sendPasswordResetCode(user.getEmail(), otp)));
	}

	/**
	 * Sets a new password when the code matches. Wrong code, expired code and unknown email look identical.
	 * {@code noRollbackFor}: the wrong-code error must not roll back the attempt counter, or the limit would never bite.
	 */
	@Transactional(noRollbackFor = ApiException.class)
	public void reset(String email, String otp, String newPassword) {
		var user = users.findByEmail(AuthService.normalize(email)).orElseThrow(PasswordResetService::invalid);
		if (!codes.verifyOtp(user.getId(), otp)) {
			throw invalid();
		}
		user.changePasswordHash(encoder.encode(newPassword));
		user.markEmailVerified(); // receiving the code proves the mailbox belongs to them
		users.save(user);
	}

	private static ApiException invalid() {
		return new ApiException(HttpStatus.BAD_REQUEST, "INVALID_CODE", INVALID_CODE);
	}
}
