package MyFirstSpringAiModel.MyFirstSpringAiModel.controllers;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RestController;

import MyFirstSpringAiModel.MyFirstSpringAiModel.dto.HistoryMessage;
import MyFirstSpringAiModel.MyFirstSpringAiModel.security.AuthenticatedUser;
import MyFirstSpringAiModel.MyFirstSpringAiModel.exception.ApiException;
import MyFirstSpringAiModel.MyFirstSpringAiModel.security.AuthInterceptor;
import MyFirstSpringAiModel.MyFirstSpringAiModel.service.ConversationService;

@RestController
public class HistoryController {

	private final ConversationService conversations;

	public HistoryController(ConversationService conversations) {
		this.conversations = conversations;
	}

	@GetMapping("/api/history")
	public List<HistoryMessage> history(
			@RequestAttribute(name = AuthInterceptor.CURRENT_USER, required = false) AuthenticatedUser user) {
		if (user == null) {
			throw ApiException.unauthorized("Sign in to see your history");
		}
		return conversations.history(user);
	}
}
