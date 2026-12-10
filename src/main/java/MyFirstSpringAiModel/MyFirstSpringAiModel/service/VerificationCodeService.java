package MyFirstSpringAiModel.MyFirstSpringAiModel.service;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import MyFirstSpringAiModel.MyFirstSpringAiModel.config.AccountMailProperties;
import MyFirstSpringAiModel.MyFirstSpringAiModel.entity.VerificationCode;
import MyFirstSpringAiModel.MyFirstSpringAiModel.entity.VerificationCode.Purpose;
import MyFirstSpringAiModel.MyFirstSpringAiModel.repository.VerificationCodeRepository;

/** Creates and checks the one-time secrets behind email verification links and password-reset codes. */
@Service
public class VerificationCodeService {

	private final VerificationCodeRepository codes;
	private final CodeHasher hasher;
	private final AccountMailProperties props;
	private final Clock clock;
	private final SecureRandom random = new SecureRandom();

	public VerificationCodeService(VerificationCodeRepository codes, CodeHasher hasher, AccountMailProperties props,
			Clock clock) {
		this.codes = codes;
		this.hasher = hasher;
		this.props = props;
		this.clock = clock;
	}

	/** Returns a fresh link token, or empty if one was issued too recently (protects the inbox from spam). */
	@Transactional
	public Optional<String> issueLinkToken(Long userId) {
		if (coolingDown(userId, Purpose.VERIFY_EMAIL)) {
			return Optional.empty();
		}
		byte[] bytes = new byte[32];
		random.nextBytes(bytes);
		String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
		store(userId, Purpose.VERIFY_EMAIL, hasher.hashToken(token), Duration.ofHours(props.verificationTtlHours()));
		return Optional.of(token);
	}

	/** Returns a fresh 6-digit code, or empty if one was issued too recently. */
	@Transactional
	public Optional<String> issueOtp(Long userId) {
		if (coolingDown(userId, Purpose.RESET_PASSWORD)) {
			return Optional.empty();
		}
		String otp = String.format("%06d", random.nextInt(1_000_000));
		store(userId, Purpose.RESET_PASSWORD, hasher.hashOtp(userId, otp), Duration.ofMinutes(props.otpTtlMinutes()));
		return Optional.of(otp);
	}

	/** Uses up a valid, unexpired link token and returns the user it belongs to. */
	@Transactional
	public Optional<Long> consumeLinkToken(String token) {
		Optional<VerificationCode> found = codes.findByCodeHashAndPurpose(hasher.hashToken(token), Purpose.VERIFY_EMAIL)
				.filter(c -> c.getExpiresAt().isAfter(clock.instant()));
		found.ifPresent(codes::delete);
		return found.map(VerificationCode::getUserId);
	}

	/**
	 * Checks a password-reset code. Every wrong guess is counted (and kept even though this returns false), and
	 * once the limit is reached the code is dead: the user must ask for a new one.
	 */
	@Transactional
	public boolean verifyOtp(Long userId, String otp) {
		Optional<VerificationCode> latest = codes.findFirstByUserIdAndPurposeOrderByIdDesc(userId, Purpose.RESET_PASSWORD)
				.filter(c -> c.getExpiresAt().isAfter(clock.instant()))
				.filter(c -> c.getAttempts() < props.otpMaxAttempts());
		if (latest.isEmpty()) {
			return false;
		}
		VerificationCode code = latest.get();
		code.recordAttempt();
		if (CodeHasher.matches(code.getCodeHash(), hasher.hashOtp(userId, otp))) {
			codes.delete(code);
			return true;
		}
		codes.save(code);
		return false;
	}

	private boolean coolingDown(Long userId, Purpose purpose) {
		Instant threshold = clock.instant().minusSeconds(props.resendCooldownSeconds());
		return codes.findFirstByUserIdAndPurposeOrderByIdDesc(userId, purpose)
				.filter(c -> c.getCreatedAt().isAfter(threshold))
				.isPresent();
	}

	private void store(Long userId, Purpose purpose, String hash, Duration ttl) {
		codes.deleteByUserIdAndPurpose(userId, purpose);
		Instant now = clock.instant();
		codes.save(new VerificationCode(userId, purpose, hash, now, now.plus(ttl)));
	}
}
