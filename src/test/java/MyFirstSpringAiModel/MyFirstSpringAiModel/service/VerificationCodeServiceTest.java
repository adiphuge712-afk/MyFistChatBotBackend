package MyFirstSpringAiModel.MyFirstSpringAiModel.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import MyFirstSpringAiModel.MyFirstSpringAiModel.config.AccountMailProperties;
import MyFirstSpringAiModel.MyFirstSpringAiModel.config.AuthProperties;
import MyFirstSpringAiModel.MyFirstSpringAiModel.entity.VerificationCode;
import MyFirstSpringAiModel.MyFirstSpringAiModel.entity.VerificationCode.Purpose;
import MyFirstSpringAiModel.MyFirstSpringAiModel.repository.VerificationCodeRepository;

class VerificationCodeServiceTest {

	private static final Instant NOW = Instant.parse("2026-09-29T10:00:00Z");
	private final VerificationCodeRepository repo = mock(VerificationCodeRepository.class);
	private final CodeHasher hasher = new CodeHasher(new AuthProperties(60, "test-secret-that-is-at-least-32-chars-long!"));
	private final AccountMailProperties props = new AccountMailProperties("f@x.com", "http://x", 24, 10, 3, 60);
	private final VerificationCodeService service =
			new VerificationCodeService(repo, hasher, props, Clock.fixed(NOW, ZoneOffset.UTC));

	private VerificationCode code(Purpose purpose, String hash, Instant created, Instant expires) {
		return new VerificationCode(1L, purpose, hash, created, expires);
	}

	@Test
	void linkTokenIsRandomStoredOnlyAsAHashAndExpiresAfterTheConfiguredTime() {
		when(repo.findFirstByUserIdAndPurposeOrderByIdDesc(1L, Purpose.VERIFY_EMAIL)).thenReturn(Optional.empty());

		String token = service.issueLinkToken(1L).orElseThrow();

		ArgumentCaptor<VerificationCode> saved = ArgumentCaptor.forClass(VerificationCode.class);
		verify(repo).save(saved.capture());
		assertNotEquals(token, saved.getValue().getCodeHash(), "the raw token must never be stored");
		assertEquals(hasher.hashToken(token), saved.getValue().getCodeHash());
		assertEquals(NOW.plusSeconds(24 * 3600), saved.getValue().getExpiresAt());
		verify(repo).deleteByUserIdAndPurpose(1L, Purpose.VERIFY_EMAIL);
		assertNotEquals(token, service.issueLinkToken(2L).orElseThrow());
	}

	@Test
	void noNewCodeInsideTheCooldown() {
		when(repo.findFirstByUserIdAndPurposeOrderByIdDesc(1L, Purpose.RESET_PASSWORD))
				.thenReturn(Optional.of(code(Purpose.RESET_PASSWORD, "h", NOW.minusSeconds(10), NOW.plusSeconds(500))));

		assertTrue(service.issueOtp(1L).isEmpty());
		verify(repo, never()).save(any());
	}

	@Test
	void otpIsSixDigitsAndStoredAsAKeyedHash() {
		when(repo.findFirstByUserIdAndPurposeOrderByIdDesc(1L, Purpose.RESET_PASSWORD))
				.thenReturn(Optional.of(code(Purpose.RESET_PASSWORD, "h", NOW.minusSeconds(120), NOW.plusSeconds(500))));

		String otp = service.issueOtp(1L).orElseThrow();

		assertTrue(otp.matches("\\d{6}"));
		ArgumentCaptor<VerificationCode> saved = ArgumentCaptor.forClass(VerificationCode.class);
		verify(repo).save(saved.capture());
		assertEquals(hasher.hashOtp(1L, otp), saved.getValue().getCodeHash());
		assertNotEquals(hasher.hashOtp(2L, otp), saved.getValue().getCodeHash(), "hash is bound to the user");
		assertEquals(NOW.plusSeconds(600), saved.getValue().getExpiresAt());
	}

	@Test
	void linkTokenWorksOnceAndOnlyBeforeItExpires() {
		VerificationCode live = code(Purpose.VERIFY_EMAIL, hasher.hashToken("tok"), NOW, NOW.plusSeconds(60));
		when(repo.findByCodeHashAndPurpose(hasher.hashToken("tok"), Purpose.VERIFY_EMAIL)).thenReturn(Optional.of(live));

		assertEquals(Optional.of(1L), service.consumeLinkToken("tok"));
		verify(repo).delete(live);

		VerificationCode old = code(Purpose.VERIFY_EMAIL, hasher.hashToken("old"), NOW.minusSeconds(999), NOW.minusSeconds(1));
		when(repo.findByCodeHashAndPurpose(hasher.hashToken("old"), Purpose.VERIFY_EMAIL)).thenReturn(Optional.of(old));
		assertTrue(service.consumeLinkToken("old").isEmpty());
		assertTrue(service.consumeLinkToken("unknown").isEmpty());
	}

	@Test
	void correctOtpIsAcceptedOnceAndDeleted() {
		VerificationCode c = code(Purpose.RESET_PASSWORD, hasher.hashOtp(1L, "123456"), NOW, NOW.plusSeconds(500));
		when(repo.findFirstByUserIdAndPurposeOrderByIdDesc(1L, Purpose.RESET_PASSWORD)).thenReturn(Optional.of(c));

		assertTrue(service.verifyOtp(1L, "123456"));
		verify(repo).delete(c);
	}

	@Test
	void wrongGuessesAreCountedAndTheCodeDiesAfterTheLimit() {
		VerificationCode c = code(Purpose.RESET_PASSWORD, hasher.hashOtp(1L, "123456"), NOW, NOW.plusSeconds(500));
		when(repo.findFirstByUserIdAndPurposeOrderByIdDesc(1L, Purpose.RESET_PASSWORD)).thenReturn(Optional.of(c));

		for (int i = 0; i < 3; i++) {
			assertFalse(service.verifyOtp(1L, "000000"));
		}
		assertEquals(3, c.getAttempts());
		verify(repo, org.mockito.Mockito.times(3)).save(c);

		assertFalse(service.verifyOtp(1L, "123456"), "even the right code is refused once attempts are used up");
		verify(repo, never()).delete(any(VerificationCode.class));
	}

	@Test
	void expiredOtpIsRefused() {
		VerificationCode c = code(Purpose.RESET_PASSWORD, hasher.hashOtp(1L, "123456"), NOW.minusSeconds(900), NOW.minusSeconds(1));
		when(repo.findFirstByUserIdAndPurposeOrderByIdDesc(eq(1L), any())).thenReturn(Optional.of(c));

		assertFalse(service.verifyOtp(1L, "123456"));
	}
}
