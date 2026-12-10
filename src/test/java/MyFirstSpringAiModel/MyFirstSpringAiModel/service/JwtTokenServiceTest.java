package MyFirstSpringAiModel.MyFirstSpringAiModel.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Base64;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;

import MyFirstSpringAiModel.MyFirstSpringAiModel.config.AuthProperties;
import MyFirstSpringAiModel.MyFirstSpringAiModel.security.AuthenticatedUser;

class JwtTokenServiceTest {

	private static final String SECRET = "test-secret-that-is-at-least-32-chars-long!";
	private final AtomicReference<Instant> now = new AtomicReference<>(Instant.parse("2026-09-29T10:00:00Z"));
	private final Clock clock = new Clock() {
		@Override public ZoneId getZone() { return ZoneId.of("UTC"); }
		@Override public Clock withZone(ZoneId zone) { return this; }
		@Override public Instant instant() { return now.get(); }
	};
	private final JwtTokenService service = new JwtTokenService(new AuthProperties(60, SECRET), clock);
	private final AuthenticatedUser user = new AuthenticatedUser(42L, "a@b.com");

	@Test
	void issuedTokenResolvesBackToTheUserWithoutAnyStorage() {
		String token = service.issue(user);

		assertEquals(Optional.of(user), service.resolve(token));
		assertEquals(3, token.split("\\.").length, "header.payload.signature");
	}

	@Test
	void tokenExpiresAfterTheConfiguredLifetime() {
		String token = service.issue(user);

		now.set(Instant.parse("2026-09-29T10:59:59Z"));
		assertTrue(service.resolve(token).isPresent());

		now.set(Instant.parse("2026-09-29T11:00:00Z"));
		assertTrue(service.resolve(token).isEmpty());
	}

	@Test
	void tamperedPayloadIsRejected() {
		String[] parts = service.issue(user).split("\\.");
		String forgedPayload = Base64.getUrlEncoder().withoutPadding().encodeToString(
				("{\"iss\":\"chatbot-backend\",\"sub\":\"1\",\"email\":\"admin@x.com\",\"exp\":9999999999}").getBytes());

		assertTrue(service.resolve(parts[0] + "." + forgedPayload + "." + parts[2]).isEmpty());
	}

	@Test
	void tokenSignedWithAnotherSecretIsRejected() {
		JwtTokenService other = new JwtTokenService(new AuthProperties(60, "another-secret-that-is-32-chars-or-more!!"), clock);

		assertTrue(service.resolve(other.issue(user)).isEmpty());
	}

	@Test
	void unsignedAlgNoneTokenIsRejected() {
		Base64.Encoder enc = Base64.getUrlEncoder().withoutPadding();
		String header = enc.encodeToString("{\"alg\":\"none\"}".getBytes());
		String payload = enc.encodeToString(
				("{\"iss\":\"chatbot-backend\",\"sub\":\"1\",\"email\":\"a@b.com\",\"exp\":9999999999}").getBytes());

		assertTrue(service.resolve(header + "." + payload + ".").isEmpty());
	}

	@Test
	void garbageIsRejected() {
		assertTrue(service.resolve("not-a-jwt").isEmpty());
		assertTrue(service.resolve("").isEmpty());
		assertTrue(service.resolve("a.b.c").isEmpty());
	}

	@Test
	void refusesToStartWithAMissingOrShortSecret() {
		assertThrows(IllegalStateException.class, () -> new JwtTokenService(new AuthProperties(60, null), clock));
		assertThrows(IllegalStateException.class, () -> new JwtTokenService(new AuthProperties(60, "too-short"), clock));
	}
}
