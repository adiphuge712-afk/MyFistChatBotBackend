package MyFirstSpringAiModel.MyFirstSpringAiModel.policy;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import MyFirstSpringAiModel.MyFirstSpringAiModel.config.LimitProperties;
import MyFirstSpringAiModel.MyFirstSpringAiModel.exception.ApiException;
import MyFirstSpringAiModel.MyFirstSpringAiModel.service.ChatIdentity;

/**
 * Guests get a fixed number of prompts per session, then must sign up. A second, looser cap per network
 * address per day stops people from resetting their session id to get unlimited free prompts.
 * Counts live in memory only.
 */
@Component
public class GuestUsageLimitPolicy implements UsageLimitPolicy {

	private static final int MAX_TRACKED = 10_000;

	private final int sessionLimit;
	private final int ipLimit;
	private final Clock clock;
	private final Map<String, Integer> sessionUsed = boundedMap();
	private final Map<String, Integer> ipUsed = boundedMap();

	public GuestUsageLimitPolicy(LimitProperties props, Clock clock) {
		this.sessionLimit = props.guestPrompts();
		this.ipLimit = props.guestIpPrompts();
		this.clock = clock;
	}

	private static Map<String, Integer> boundedMap() {
		return Collections.synchronizedMap(new LinkedHashMap<>(16, 0.75f, true) {
			@Override
			protected boolean removeEldestEntry(Map.Entry<String, Integer> eldest) {
				return size() > MAX_TRACKED;
			}
		});
	}

	@Override
	public boolean supports(ChatIdentity identity) {
		return identity.isGuest();
	}

	@Override
	public void check(ChatIdentity identity) {
		if (remaining(identity) <= 0) {
			throw new ApiException(HttpStatus.FORBIDDEN, "SIGNUP_REQUIRED",
					"You have used your free prompts. Please sign up to continue.");
		}
	}

	@Override
	public void record(ChatIdentity identity) {
		sessionUsed.merge(identity.memoryKey(), 1, Integer::sum);
		String ipKey = ipKey(identity);
		if (ipKey != null) {
			ipUsed.merge(ipKey, 1, Integer::sum);
		}
	}

	@Override
	public int remaining(ChatIdentity identity) {
		int bySession = sessionLimit - sessionUsed.getOrDefault(identity.memoryKey(), 0);
		String ipKey = ipKey(identity);
		int byIp = ipKey == null ? Integer.MAX_VALUE : ipLimit - ipUsed.getOrDefault(ipKey, 0);
		return Math.max(0, Math.min(bySession, byIp));
	}

	private String ipKey(ChatIdentity identity) {
		if (identity.clientIp() == null || identity.clientIp().isBlank()) {
			return null;
		}
		return LocalDate.now(clock.withZone(ZoneOffset.UTC)) + "|" + identity.clientIp();
	}
}
