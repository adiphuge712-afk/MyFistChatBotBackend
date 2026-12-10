package MyFirstSpringAiModel.MyFirstSpringAiModel.service;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.stereotype.Service;

import MyFirstSpringAiModel.MyFirstSpringAiModel.exception.ChatServiceException;

@Service
public class AiChatService implements ChatService {

	static final String DEFAULT_CONVERSATION_ID = "default";

	private final ChatClient chatClient;

	public AiChatService(ChatClient chatClient) {
		this.chatClient = chatClient;
	}

	@Override
	public String ask(String conversationId, String message) {
		String id = (conversationId == null || conversationId.isBlank()) ? DEFAULT_CONVERSATION_ID : conversationId;
		try {
			return chatClient.prompt()
					.user(message)
					.advisors(a -> a.param(ChatMemory.CONVERSATION_ID, id))
					.call()
					.content();
		} catch (RuntimeException e) {
			throw new ChatServiceException("The AI model could not produce a response", e);
		}
	}
}
