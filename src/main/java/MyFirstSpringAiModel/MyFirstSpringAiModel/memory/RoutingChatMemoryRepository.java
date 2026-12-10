package MyFirstSpringAiModel.MyFirstSpringAiModel.memory;

import java.util.List;

import org.springframework.ai.chat.memory.ChatMemoryRepository;
import org.springframework.ai.chat.messages.Message;

/**
 * Sends conversations whose id starts with the guest prefix to a volatile store and everything else to a
 * durable one, so guest chats vanish with the process while signed-in users keep their model context.
 */
public class RoutingChatMemoryRepository implements ChatMemoryRepository {

	private final String volatilePrefix;
	private final ChatMemoryRepository volatileStore;
	private final ChatMemoryRepository durableStore;

	public RoutingChatMemoryRepository(String volatilePrefix, ChatMemoryRepository volatileStore,
			ChatMemoryRepository durableStore) {
		this.volatilePrefix = volatilePrefix;
		this.volatileStore = volatileStore;
		this.durableStore = durableStore;
	}

	private ChatMemoryRepository route(String conversationId) {
		return conversationId.startsWith(volatilePrefix) ? volatileStore : durableStore;
	}

	@Override
	public List<String> findConversationIds() {
		return java.util.stream.Stream.concat(volatileStore.findConversationIds().stream(),
				durableStore.findConversationIds().stream()).toList();
	}

	@Override
	public List<Message> findByConversationId(String conversationId) {
		return route(conversationId).findByConversationId(conversationId);
	}

	@Override
	public void saveAll(String conversationId, List<Message> messages) {
		route(conversationId).saveAll(conversationId, messages);
	}

	@Override
	public void deleteByConversationId(String conversationId) {
		route(conversationId).deleteByConversationId(conversationId);
	}
}
