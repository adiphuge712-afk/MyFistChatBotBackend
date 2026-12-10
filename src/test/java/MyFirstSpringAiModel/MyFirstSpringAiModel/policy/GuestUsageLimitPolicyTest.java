package MyFirstSpringAiModel.MyFirstSpringAiModel.policy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;

import MyFirstSpringAiModel.MyFirstSpringAiModel.config.LimitProperties;
import MyFirstSpringAiModel.MyFirstSpringAiModel.exception.ApiException;
import MyFirstSpringAiModel.MyFirstSpringAiModel.service.ChatIdentity;

class GuestUsageLimitPolicyTest {

	private final GuestUsageLimitPolicy policy =
			new GuestUsageLimitPolicy(new LimitProperties(3, 5, 50), Clock.systemUTC());

	@Test
	void blocksAfterSessionLimitWithSignupCode() {
		ChatIdentity guest = new ChatIdentity(null, "g1", "1.1.1.1");
		for (int i = 0; i < 3; i++) {
			policy.check(guest);
			policy.record(guest);
		}
		assertEquals(0, policy.remaining(guest));
		ApiException e = assertThrows(ApiException.class, () -> policy.check(guest));
		assertEquals("SIGNUP_REQUIRED", e.getCode());
	}

	@Test
	void sessionsAreCountedSeparately() {
		policy.record(new ChatIdentity(null, "a", "1.1.1.1"));
		assertEquals(2, policy.remaining(new ChatIdentity(null, "a", "1.1.1.1")));
		assertEquals(3, policy.remaining(new ChatIdentity(null, "b", "2.2.2.2")));
	}

	@Test
	void resettingTheSessionIdDoesNotBypassTheIpCap() {
		for (int i = 0; i < 5; i++) {
			ChatIdentity freshSession = new ChatIdentity(null, "session-" + i, "9.9.9.9");
			policy.check(freshSession);
			policy.record(freshSession);
		}
		ChatIdentity another = new ChatIdentity(null, "session-new", "9.9.9.9");
		assertEquals(0, policy.remaining(another));
		assertThrows(ApiException.class, () -> policy.check(another));
		// a different address is unaffected
		assertEquals(3, policy.remaining(new ChatIdentity(null, "session-new", "8.8.8.8")));
	}

	@Test
	void ipCapResetsTheNextDay() {
		java.util.concurrent.atomic.AtomicReference<Instant> now =
				new java.util.concurrent.atomic.AtomicReference<>(Instant.parse("2026-09-29T10:00:00Z"));
		Clock movingClock = new Clock() {
			@Override public java.time.ZoneId getZone() { return ZoneOffset.UTC; }
			@Override public Clock withZone(java.time.ZoneId zone) { return this; }
			@Override public Instant instant() { return now.get(); }
		};
		GuestUsageLimitPolicy p = new GuestUsageLimitPolicy(new LimitProperties(100, 1, 50), movingClock);
		ChatIdentity guest = new ChatIdentity(null, "x", "7.7.7.7");

		p.record(guest);
		assertEquals(0, p.remaining(guest));

		now.set(Instant.parse("2026-09-30T00:00:01Z"));
		assertEquals(1, p.remaining(guest));
	}
}
