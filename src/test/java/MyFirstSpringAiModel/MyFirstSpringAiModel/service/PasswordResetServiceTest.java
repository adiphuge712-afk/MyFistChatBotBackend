package MyFirstSpringAiModel.MyFirstSpringAiModel.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import MyFirstSpringAiModel.MyFirstSpringAiModel.entity.User;
import MyFirstSpringAiModel.MyFirstSpringAiModel.exception.ApiException;
import MyFirstSpringAiModel.MyFirstSpringAiModel.mail.AccountMailer;
import MyFirstSpringAiModel.MyFirstSpringAiModel.repository.UserRepository;

class PasswordResetServiceTest {

	private final UserRepository users = mock(UserRepository.class);
	private final VerificationCodeService codes = mock(VerificationCodeService.class);
	private final AccountMailer mailer = mock(AccountMailer.class);
	private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
	private final PasswordResetService service = new PasswordResetService(users, encoder, codes, mailer);
	private final User user = new User("a@b.com", encoder.encode("old-password"), Instant.EPOCH, false);

	@Test
	void knownAccountGetsTheCodeByEmail() {
		when(users.findByEmail("a@b.com")).thenReturn(Optional.of(user));
		when(codes.issueOtp(any())).thenReturn(Optional.of("123456"));

		service.requestCode(" A@b.com");

		verify(mailer).sendPasswordResetCode("a@b.com", "123456");
	}

	@Test
	void unknownAccountGetsNothingAndNoError() {
		when(users.findByEmail("x@y.com")).thenReturn(Optional.empty());

		service.requestCode("x@y.com");

		verify(mailer, never()).sendPasswordResetCode(any(), any());
	}

	@Test
	void noSecondCodeWhileTheCooldownIsActive() {
		when(users.findByEmail("a@b.com")).thenReturn(Optional.of(user));
		when(codes.issueOtp(any())).thenReturn(Optional.empty());

		service.requestCode("a@b.com");

		verify(mailer, never()).sendPasswordResetCode(any(), any());
	}

	@Test
	void correctCodeChangesThePasswordAndVerifiesTheEmail() {
		when(users.findByEmail("a@b.com")).thenReturn(Optional.of(user));
		when(codes.verifyOtp(any(), org.mockito.ArgumentMatchers.eq("123456"))).thenReturn(true);

		service.reset("a@b.com", "123456", "brand-new-pass");

		assertTrue(encoder.matches("brand-new-pass", user.getPasswordHash()));
		assertTrue(user.isEmailVerified());
		verify(users).save(user);
	}

	@Test
	void wrongCodeLeavesThePasswordAlone() {
		when(users.findByEmail("a@b.com")).thenReturn(Optional.of(user));
		when(codes.verifyOtp(any(), any())).thenReturn(false);

		ApiException e = assertThrows(ApiException.class, () -> service.reset("a@b.com", "000000", "brand-new-pass"));

		assertEquals("INVALID_CODE", e.getCode());
		assertTrue(encoder.matches("old-password", user.getPasswordHash()));
		verify(users, never()).save(any());
	}

	@Test
	void unknownEmailLooksLikeAWrongCode() {
		when(users.findByEmail("x@y.com")).thenReturn(Optional.empty());

		ApiException e = assertThrows(ApiException.class, () -> service.reset("x@y.com", "123456", "brand-new-pass"));

		assertEquals("INVALID_CODE", e.getCode());
	}
}
