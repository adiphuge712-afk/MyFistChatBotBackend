package MyFirstSpringAiModel.MyFirstSpringAiModel.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;

import MyFirstSpringAiModel.MyFirstSpringAiModel.exception.ChatServiceException;

class AiChatServiceTest {

	private final ChatClient chatClient = mock(ChatClient.class, org.mockito.Answers.RETURNS_DEEP_STUBS);
	private final AiChatService service = new AiChatService(chatClient);

	@Test
	void returnsModelReply() {
		when(chatClient.prompt().user(any(String.class)).advisors(any(java.util.function.Consumer.class)).call().content())
				.thenReturn("hello");

		assertEquals("hello", service.ask("c1", "hi"));
	}

	@Test
	void usesDefaultConversationWhenIdMissing() {
		when(chatClient.prompt().user(any(String.class)).advisors(any(java.util.function.Consumer.class)).call().content())
				.thenReturn("ok");

		assertEquals("ok", service.ask(null, "hi"));
		assertEquals("ok", service.ask("  ", "hi"));
	}

	@Test
	void wrapsProviderFailure() {
		when(chatClient.prompt()).thenThrow(new IllegalStateException("boom"));

		assertThrows(ChatServiceException.class, () -> service.ask("c1", "hi"));
	}
}
