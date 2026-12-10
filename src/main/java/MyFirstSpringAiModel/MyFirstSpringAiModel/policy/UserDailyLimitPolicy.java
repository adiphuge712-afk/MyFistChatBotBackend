package MyFirstSpringAiModel.MyFirstSpringAiModel.policy;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import MyFirstSpringAiModel.MyFirstSpringAiModel.config.LimitProperties;
import MyFirstSpringAiModel.MyFirstSpringAiModel.entity.ChatMessage;
import MyFirstSpringAiModel.MyFirstSpringAiModel.exception.ApiException;
import MyFirstSpringAiModel.MyFirstSpringAiModel.repository.ChatMessageRepository;
import MyFirstSpringAiModel.MyFirstSpringAiModel.service.ChatIdentity;

/** Signed-in users get a daily quota (UTC day), counted from their stored prompts. */
@Component
public class UserDailyLimitPolicy implements UsageLimitPolicy {

	private final int limit;
	private final ChatMessageRepository messages;
	private final Clock clock;

	public UserDailyLimitPolicy(LimitProperties props, ChatMessageRepository messages, Clock clock) {
		this.limit = props.userDailyPrompts();
		this.messages = messages;
		this.clock = clock;
	}

	@Override
	public boolean supports(ChatIdentity identity) {
		return !identity.isGuest();
	}

	@Override
	public void check(ChatIdentity identity) {
		if (remaining(identity) <= 0) {
			throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "DAILY_LIMIT",
					"Daily limit of " + limit + " prompts reached. Come back tomorrow.");
		}
	}

	/** No-op: ConversationService stores the prompt in the history before calling the model, which counts it. */
	@Override
	public void record(ChatIdentity identity) {
	}

	@Override
	public int remaining(ChatIdentity identity) {
		Instant startOfDay = LocalDate.now(clock).atStartOfDay().toInstant(ZoneOffset.UTC);
		long used = messages.countByUserIdAndSenderAndCreatedAtGreaterThanEqual(
				identity.user().id(), ChatMessage.USER, startOfDay);
		return (int) Math.max(0, limit - used);
	}
}
