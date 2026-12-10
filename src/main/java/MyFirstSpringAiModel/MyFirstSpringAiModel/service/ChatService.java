package MyFirstSpringAiModel.MyFirstSpringAiModel.service;

/** Abstraction the web layer depends on; the AI provider is an implementation detail. */
public interface ChatService {

	String ask(String conversationId, String message);
}
