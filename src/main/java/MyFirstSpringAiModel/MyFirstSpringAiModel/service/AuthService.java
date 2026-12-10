package MyFirstSpringAiModel.MyFirstSpringAiModel.service;

import java.time.Clock;
import java.util.Locale;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import MyFirstSpringAiModel.MyFirstSpringAiModel.dto.AuthResponse;
import MyFirstSpringAiModel.MyFirstSpringAiModel.entity.User;
import MyFirstSpringAiModel.MyFirstSpringAiModel.exception.ApiException;
import MyFirstSpringAiModel.MyFirstSpringAiModel.mail.AccountMailer;
import MyFirstSpringAiModel.MyFirstSpringAiModel.repository.UserRepository;
import MyFirstSpringAiModel.MyFirstSpringAiModel.security.AuthenticatedUser;

@Service
public class AuthService {

	static final String INVALID_LINK = "This verification link is invalid or has expired. Request a new one.";

	private final UserRepository users;
	private final PasswordEncoder encoder;
	private final TokenService tokens;
	private final VerificationCodeService codes;
	private final AccountMailer mailer;
	private final Clock clock;

	public AuthService(UserRepository users, PasswordEncoder encoder, TokenService tokens,
			VerificationCodeService codes, AccountMailer mailer, Clock clock) {
		this.users = users;
		this.encoder = encoder;
		this.tokens = tokens;
		this.codes = codes;
		this.mailer = mailer;
		this.clock = clock;
	}

	/**
	 * Creates the account (unverified) and emails a verification link. Registering an address that is still
	 * unverified just replaces the pending password and sends a new link; a verified address is refused.
	 */
	@Transactional
	public void register(String email, String password) {
		String normalized = normalize(email);
		User user = users.findByEmail(normalized).orElse(null);
		if (user == null) {
			user = users.save(new User(normalized, encoder.encode(password), clock.instant(), false));
		} else if (user.isEmailVerified()) {
			throw ApiException.conflict("An account with this email already exists");
		} else {
			user.changePasswordHash(encoder.encode(password));
			users.save(user);
		}
		sendVerification(user);
	}

	public AuthResponse login(String email, String password) {
		User user = users.findByEmail(normalize(email))
				.filter(u -> encoder.matches(password, u.getPasswordHash()))
				.orElseThrow(() -> ApiException.unauthorized("Invalid email or password"));
		if (!user.isEmailVerified()) {
			throw new ApiException(HttpStatus.FORBIDDEN, "EMAIL_NOT_VERIFIED",
					"Please verify your email first. Check your inbox for the link.");
		}
		return tokenFor(user);
	}

	/** Uses up a verification link and signs the user in. */
	@Transactional
	public AuthResponse verifyEmail(String token) {
		Long userId = codes.consumeLinkToken(token).orElseThrow(() -> invalidLink());
		User user = users.findById(userId).orElseThrow(() -> invalidLink());
		user.markEmailVerified();
		users.save(user);
		return tokenFor(user);
	}

	/** Silent for unknown or already-verified addresses so it cannot be used to discover accounts. */
	@Transactional
	public void resendVerification(String email) {
		users.findByEmail(normalize(email)).filter(u -> !u.isEmailVerified()).ifPresent(this::sendVerification);
	}

	private void sendVerification(User user) {
		codes.issueLinkToken(user.getId()).ifPresent(token -> mailer.sendVerificationLink(user.getEmail(), token));
	}

	private static ApiException invalidLink() {
		return new ApiException(HttpStatus.BAD_REQUEST, "INVALID_TOKEN", INVALID_LINK);
	}

	private AuthResponse tokenFor(User user) {
		return new AuthResponse(tokens.issue(new AuthenticatedUser(user.getId(), user.getEmail())), user.getEmail());
	}

	static String normalize(String email) {
		return email.trim().toLowerCase(Locale.ROOT);
	}
}
