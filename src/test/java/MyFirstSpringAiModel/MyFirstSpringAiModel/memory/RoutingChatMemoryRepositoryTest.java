package MyFirstSpringAiModel.MyFirstSpringAiModel.memory;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.memory.ChatMemoryRepository;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;

class RoutingChatMemoryRepositoryTest {

	private final ChatMemoryRepository volatileStore = mock(ChatMemoryRepository.class);
	private final ChatMemoryRepository durableStore = mock(ChatMemoryRepository.class);
	private final RoutingChatMemoryRepository repo = new RoutingChatMemoryRepository("guest-", volatileStore, durableStore);
	private final List<Message> msgs = List.of(new UserMessage("hi"));

	@Test
	void guestConversationsStayInMemory() {
		repo.saveAll("guest-abc", msgs);
		verify(volatileStore).saveAll("guest-abc", msgs);
		verify(durableStore, never()).saveAll(any(), any());
	}

	@Test
	void userConversationsAreDurable() {
		repo.saveAll("user-7", msgs);
		verify(durableStore).saveAll("user-7", msgs);
		verify(volatileStore, never()).saveAll(any(), any());
	}

	@Test
	void readsAndDeletesAreRoutedToo() {
		org.mockito.Mockito.when(durableStore.findByConversationId("user-7")).thenReturn(msgs);
		assertEquals(msgs, repo.findByConversationId("user-7"));
		repo.deleteByConversationId("guest-1");
		verify(volatileStore).deleteByConversationId("guest-1");
	}
}
