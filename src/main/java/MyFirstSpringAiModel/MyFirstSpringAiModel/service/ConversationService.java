package MyFirstSpringAiModel.MyFirstSpringAiModel.service;

import java.time.Clock;
import java.util.List;

import org.springframework.stereotype.Service;

import MyFirstSpringAiModel.MyFirstSpringAiModel.dto.ChatResponse;
import MyFirstSpringAiModel.MyFirstSpringAiModel.dto.HistoryMessage;
import MyFirstSpringAiModel.MyFirstSpringAiModel.entity.ChatMessage;
import MyFirstSpringAiModel.MyFirstSpringAiModel.entity.UploadedFile;
import MyFirstSpringAiModel.MyFirstSpringAiModel.security.AuthenticatedUser;
import MyFirstSpringAiModel.MyFirstSpringAiModel.exception.ApiException;
import MyFirstSpringAiModel.MyFirstSpringAiModel.policy.UsageLimitPolicy;
import MyFirstSpringAiModel.MyFirstSpringAiModel.repository.ChatMessageRepository;

/** Orchestrates one chat turn: quota check, optional file context, the model call and persistence. */
@Service
public class ConversationService {

	static final int MAX_FILE_CHARS = 20_000;

	private final ChatService chatService;
	private final List<UsageLimitPolicy> policies;
	private final ChatMessageRepository messages;
	private final FileService files;
	private final Clock clock;

	public ConversationService(ChatService chatService, List<UsageLimitPolicy> policies,
			ChatMessageRepository messages, FileService files, Clock clock) {
		this.chatService = chatService;
		this.policies = policies;
		this.messages = messages;
		this.files = files;
		this.clock = clock;
	}

	public ChatResponse reply(ChatIdentity identity, String message, Long fileId) {
		UsageLimitPolicy policy = policies.stream().filter(p -> p.supports(identity)).findFirst()
				.orElseThrow(() -> new IllegalStateException("No usage policy for identity"));
		policy.check(identity);

		UploadedFile file = null;
		if (fileId != null) {
			if (identity.isGuest()) {
				throw ApiException.unauthorized("Sign in to attach files");
			}
			file = files.find(identity.user(), fileId);
		}

		// The prompt counts from the moment it is accepted, so failed model calls still use up quota.
		policy.record(identity);
		boolean signedIn = !identity.isGuest();
		if (signedIn) {
			messages.save(new ChatMessage(identity.user().id(), ChatMessage.USER, message,
					file == null ? null : file.getFilename(), clock.instant()));
		}

		String reply = chatService.ask(identity.memoryKey(), buildPrompt(message, file));

		if (signedIn) {
			messages.save(new ChatMessage(identity.user().id(), ChatMessage.BOT, reply, null, clock.instant()));
		}
		return new ChatResponse(reply, policy.remaining(identity));
	}

	public List<HistoryMessage> history(AuthenticatedUser user) {
		return messages.findByUserIdOrderByIdAsc(user.id()).stream()
				.map(m -> new HistoryMessage(m.getSender(), m.getText(), m.getAttachmentName()))
				.toList();
	}

	static String buildPrompt(String message, UploadedFile file) {
		if (file == null) {
			return message;
		}
		String content = file.getContent();
		String note = "";
		if (content.length() > MAX_FILE_CHARS) {
			content = content.substring(0, MAX_FILE_CHARS);
			note = "\n(file truncated)";
		}
		return "The user attached a file named \"" + file.getFilename() + "\":\n```\n" + content + "\n```" + note
				+ "\n\n" + message;
	}
}
