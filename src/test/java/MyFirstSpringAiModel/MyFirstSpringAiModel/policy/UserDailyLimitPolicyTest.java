package MyFirstSpringAiModel.MyFirstSpringAiModel.policy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;

import MyFirstSpringAiModel.MyFirstSpringAiModel.config.LimitProperties;
import MyFirstSpringAiModel.MyFirstSpringAiModel.entity.ChatMessage;
import MyFirstSpringAiModel.MyFirstSpringAiModel.security.AuthenticatedUser;
import MyFirstSpringAiModel.MyFirstSpringAiModel.exception.ApiException;
import MyFirstSpringAiModel.MyFirstSpringAiModel.repository.ChatMessageRepository;
import MyFirstSpringAiModel.MyFirstSpringAiModel.service.ChatIdentity;

class UserDailyLimitPolicyTest {

	private final ChatMessageRepository repo = mock(ChatMessageRepository.class);
	private final Clock clock = Clock.fixed(Instant.parse("2026-09-29T10:00:00Z"), ZoneOffset.UTC);
	private final UserDailyLimitPolicy policy = new UserDailyLimitPolicy(new LimitProperties(20, 60, 5), repo, clock);
	private final ChatIdentity user = new ChatIdentity(new AuthenticatedUser(1L, "a@b.com"), null);

	@Test
	void countsFromStartOfUtcDay() {
		when(repo.countByUserIdAndSenderAndCreatedAtGreaterThanEqual(any(), eq(ChatMessage.USER),
				eq(Instant.parse("2026-09-29T00:00:00Z")))).thenReturn(2L);

		assertEquals(3, policy.remaining(user));
		assertDoesNotThrow(() -> policy.check(user));
	}

	@Test
	void blocksWithDailyLimitCode() {
		when(repo.countByUserIdAndSenderAndCreatedAtGreaterThanEqual(any(), any(), any())).thenReturn(5L);

		ApiException e = assertThrows(ApiException.class, () -> policy.check(user));
		assertEquals("DAILY_LIMIT", e.getCode());
		assertEquals(0, policy.remaining(user));
	}
}
