package MyFirstSpringAiModel.MyFirstSpringAiModel.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import MyFirstSpringAiModel.MyFirstSpringAiModel.dto.AuthResponse;
import MyFirstSpringAiModel.MyFirstSpringAiModel.entity.User;
import MyFirstSpringAiModel.MyFirstSpringAiModel.exception.ApiException;
import MyFirstSpringAiModel.MyFirstSpringAiModel.mail.AccountMailer;
import MyFirstSpringAiModel.MyFirstSpringAiModel.repository.UserRepository;

class AuthServiceTest {

	private final UserRepository users = mock(UserRepository.class);
	private final TokenService tokens = mock(TokenService.class);
	private final VerificationCodeService codes = mock(VerificationCodeService.class);
	private final AccountMailer mailer = mock(AccountMailer.class);
	private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
	private final AuthService service = new AuthService(users, encoder, tokens, codes, mailer, Clock.systemUTC());

	@Test
	void registerCreatesAnUnverifiedAccountAndEmailsTheLink() {
		when(users.findByEmail("a@b.com")).thenReturn(Optional.empty());
		when(users.save(any(User.class))).thenAnswer(i -> i.getArgument(0));
		when(codes.issueLinkToken(any())).thenReturn(Optional.of("link-token"));

		service.register("  A@B.com ", "password1");

		org.mockito.ArgumentCaptor<User> saved = org.mockito.ArgumentCaptor.forClass(User.class);
		verify(users).save(saved.capture());
		assertEquals("a@b.com", saved.getValue().getEmail());
		assertFalse(saved.getValue().isEmailVerified());
		assertTrue(encoder.matches("password1", saved.getValue().getPasswordHash()));
		verify(mailer).sendVerificationLink("a@b.com", "link-token");
		verify(tokens, never()).issue(any());
	}

	@Test
	void registerRefusesAnAddressThatIsAlreadyVerified() {
		when(users.findByEmail("a@b.com")).thenReturn(Optional.of(new User("a@b.com", "h", Instant.EPOCH, true)));

		ApiException e = assertThrows(ApiException.class, () -> service.register("a@b.com", "password1"));

		assertEquals("CONFLICT", e.getCode());
		verify(mailer, never()).sendVerificationLink(any(), any());
	}

	@Test
	void registeringAnUnverifiedAddressAgainReplacesThePasswordAndResendsTheLink() {
		User pending = new User("a@b.com", encoder.encode("old-password"), Instant.EPOCH, false);
		when(users.findByEmail("a@b.com")).thenReturn(Optional.of(pending));
		when(codes.issueLinkToken(any())).thenReturn(Optional.of("t2"));

		service.register("a@b.com", "new-password1");

		assertTrue(encoder.matches("new-password1", pending.getPasswordHash()));
		verify(mailer).sendVerificationLink("a@b.com", "t2");
	}

	@Test
	void noEmailIsSentWhileTheResendCooldownIsActive() {
		when(users.findByEmail("a@b.com")).thenReturn(Optional.empty());
		when(users.save(any(User.class))).thenAnswer(i -> i.getArgument(0));
		when(codes.issueLinkToken(any())).thenReturn(Optional.empty());

		service.register("a@b.com", "password1");

		verify(mailer, never()).sendVerificationLink(any(), any());
	}

	@Test
	void loginRequiresAVerifiedEmailButOnlyAfterTheCorrectPassword() {
		User unverified = new User("a@b.com", encoder.encode("password1"), Instant.EPOCH, false);
		when(users.findByEmail("a@b.com")).thenReturn(Optional.of(unverified));

		ApiException blocked = assertThrows(ApiException.class, () -> service.login("a@b.com", "password1"));
		assertEquals("EMAIL_NOT_VERIFIED", blocked.getCode());

		ApiException wrong = assertThrows(ApiException.class, () -> service.login("a@b.com", "wrong-password"));
		assertEquals("UNAUTHORIZED", wrong.getCode(), "a wrong password must not reveal that the account exists");
	}

	@Test
	void verifiedUserCanLogIn() {
		User u = new User("a@b.com", encoder.encode("password1"), Instant.EPOCH, true);
		when(users.findByEmail("a@b.com")).thenReturn(Optional.of(u));
		when(tokens.issue(any())).thenReturn("jwt");

		assertEquals("jwt", service.login("a@b.com", "password1").token());
	}

	@Test
	void loginUnknownUserIsUnauthorized() {
		when(users.findByEmail("x@y.com")).thenReturn(Optional.empty());
		assertThrows(ApiException.class, () -> service.login("x@y.com", "password1"));
	}

	@Test
	void verifyingAValidLinkMarksTheUserVerifiedAndSignsThemIn() {
		User u = new User("a@b.com", "h", Instant.EPOCH, false);
		when(codes.consumeLinkToken("good")).thenReturn(Optional.of(7L));
		when(users.findById(7L)).thenReturn(Optional.of(u));
		when(tokens.issue(any())).thenReturn("jwt");

		AuthResponse r = service.verifyEmail("good");

		assertTrue(u.isEmailVerified());
		assertEquals("jwt", r.token());
		verify(users).save(u);
	}

	@Test
	void anInvalidOrUsedLinkIsRejected() {
		when(codes.consumeLinkToken("bad")).thenReturn(Optional.empty());
		ApiException e = assertThrows(ApiException.class, () -> service.verifyEmail("bad"));
		assertEquals("INVALID_TOKEN", e.getCode());
	}

	@Test
	void resendOnlyMailsUnverifiedAccountsAndSaysNothingOtherwise() {
		User unverified = new User("a@b.com", "h", Instant.EPOCH, false);
		User verified = new User("v@b.com", "h", Instant.EPOCH, true);
		when(users.findByEmail("a@b.com")).thenReturn(Optional.of(unverified));
		when(users.findByEmail("v@b.com")).thenReturn(Optional.of(verified));
		when(users.findByEmail("nobody@b.com")).thenReturn(Optional.empty());
		when(codes.issueLinkToken(any())).thenReturn(Optional.of("t"));

		service.resendVerification("a@b.com");
		service.resendVerification("v@b.com");
		service.resendVerification("nobody@b.com");

		verify(mailer).sendVerificationLink(eq("a@b.com"), eq("t"));
		verify(mailer, org.mockito.Mockito.times(1)).sendVerificationLink(any(), any());
	}
}
