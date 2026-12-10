package MyFirstSpringAiModel.MyFirstSpringAiModel.controllers;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import MyFirstSpringAiModel.MyFirstSpringAiModel.dto.ChatRequest;
import MyFirstSpringAiModel.MyFirstSpringAiModel.dto.ChatResponse;
import MyFirstSpringAiModel.MyFirstSpringAiModel.security.AuthenticatedUser;
import MyFirstSpringAiModel.MyFirstSpringAiModel.security.AuthInterceptor;
import MyFirstSpringAiModel.MyFirstSpringAiModel.service.ChatIdentity;
import MyFirstSpringAiModel.MyFirstSpringAiModel.service.ConversationService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

/** HTTP adapter only: validates input, delegates to {@link ConversationService}. */
@RestController
public class AiControllers {

	private final ConversationService conversations;

	public AiControllers(ConversationService conversations) {
		this.conversations = conversations;
	}

	@GetMapping("/")
	public ResponseEntity<String> health() {
		return ResponseEntity.ok("Tested Ok....");
	}

	@PostMapping("/api/chat")
	public ResponseEntity<ChatResponse> chat(@Valid @RequestBody ChatRequest request,
			@RequestAttribute(name = AuthInterceptor.CURRENT_USER, required = false) AuthenticatedUser user,
			HttpServletRequest http) {
		ChatIdentity identity = new ChatIdentity(user, request.conversationId(), http.getRemoteAddr());
		return ResponseEntity.ok(conversations.reply(identity, request.message(), request.fileId()));
	}
}
