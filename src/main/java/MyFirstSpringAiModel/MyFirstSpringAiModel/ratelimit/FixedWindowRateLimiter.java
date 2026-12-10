package MyFirstSpringAiModel.MyFirstSpringAiModel.ratelimit;

import java.time.Clock;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** Allows up to {@code limit} calls per key per minute. In memory, bounded, and safe for concurrent use. */
public class FixedWindowRateLimiter {

	private static final int MAX_TRACKED_KEYS = 10_000;

	private record Window(long minute, int count) {
	}

	private final int limit;
	private final Clock clock;
	private final Map<String, Window> windows = Collections.synchronizedMap(new LinkedHashMap<>(16, 0.75f, true) {
		@Override
		protected boolean removeEldestEntry(Map.Entry<String, Window> eldest) {
			return size() > MAX_TRACKED_KEYS;
		}
	});

	public FixedWindowRateLimiter(int limit, Clock clock) {
		this.limit = limit;
		this.clock = clock;
	}

	/** Returns true and counts the call if the key is still within its limit for the current minute. */
	public boolean tryAcquire(String key) {
		long minute = clock.millis() / 60_000;
		boolean[] allowed = { false };
		windows.compute(key, (k, w) -> {
			Window current = (w == null || w.minute() != minute) ? new Window(minute, 0) : w;
			if (current.count() >= limit) {
				return current;
			}
			allowed[0] = true;
			return new Window(minute, current.count() + 1);
		});
		return allowed[0];
	}
}
