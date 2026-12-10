package MyFirstSpringAiModel.MyFirstSpringAiModel.ratelimit;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import MyFirstSpringAiModel.MyFirstSpringAiModel.controllers.AuthController;
import MyFirstSpringAiModel.MyFirstSpringAiModel.exception.GlobalExceptionHandler;
import MyFirstSpringAiModel.MyFirstSpringAiModel.service.AuthService;
import MyFirstSpringAiModel.MyFirstSpringAiModel.service.PasswordResetService;

class RateLimitTest {

	private final AtomicReference<Instant> now = new AtomicReference<>(Instant.parse("2026-09-29T10:00:10Z"));
	private final Clock clock = new Clock() {
		@Override public ZoneId getZone() { return ZoneId.of("UTC"); }
		@Override public Clock withZone(ZoneId zone) { return this; }
		@Override public Instant instant() { return now.get(); }
	};

	@Test
	void allowsUpToTheLimitThenBlocksUntilNextMinute() {
		FixedWindowRateLimiter limiter = new FixedWindowRateLimiter(3, clock);
		for (int i = 0; i < 3; i++) {
			assertTrue(limiter.tryAcquire("1.1.1.1"));
		}
		assertFalse(limiter.tryAcquire("1.1.1.1"));
		assertTrue(limiter.tryAcquire("2.2.2.2"), "other clients are unaffected");

		now.set(Instant.parse("2026-09-29T10:01:00Z"));
		assertTrue(limiter.tryAcquire("1.1.1.1"), "a new minute starts a new window");
	}

	@Test
	void blockedCallsAreNotCountedIntoTheNextWindow() {
		FixedWindowRateLimiter limiter = new FixedWindowRateLimiter(1, clock);
		assertTrue(limiter.tryAcquire("k"));
		for (int i = 0; i < 50; i++) {
			assertFalse(limiter.tryAcquire("k"));
		}
		now.set(Instant.parse("2026-09-29T10:01:05Z"));
		assertTrue(limiter.tryAcquire("k"));
	}

	@Test
	void authEndpointsReturn429WithRateLimitedCode() throws Exception {
		MockMvc mvc = MockMvcBuilders.standaloneSetup(new AuthController(mock(AuthService.class), mock(PasswordResetService.class)))
				.setControllerAdvice(new GlobalExceptionHandler())
				.addInterceptors(new AuthRateLimitInterceptor(new FixedWindowRateLimiter(2, clock)))
				.build();
		String body = "{\"email\":\"a@b.com\",\"password\":\"password1\"}";

		for (int i = 0; i < 2; i++) {
			mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(body))
					.andExpect(status().isOk());
		}
		mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(body))
				.andExpect(status().isTooManyRequests())
				.andExpect(jsonPath("$.code").value("RATE_LIMITED"));
	}
}
