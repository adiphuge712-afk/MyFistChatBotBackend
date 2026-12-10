package MyFirstSpringAiModel.MyFirstSpringAiModel.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;

import MyFirstSpringAiModel.MyFirstSpringAiModel.config.LimitProperties;
import MyFirstSpringAiModel.MyFirstSpringAiModel.dto.ChatResponse;
import MyFirstSpringAiModel.MyFirstSpringAiModel.entity.ChatMessage;
import MyFirstSpringAiModel.MyFirstSpringAiModel.entity.UploadedFile;
import MyFirstSpringAiModel.MyFirstSpringAiModel.security.AuthenticatedUser;
import MyFirstSpringAiModel.MyFirstSpringAiModel.exception.ApiException;
import MyFirstSpringAiModel.MyFirstSpringAiModel.exception.ChatServiceException;
import MyFirstSpringAiModel.MyFirstSpringAiModel.policy.GuestUsageLimitPolicy;
import MyFirstSpringAiModel.MyFirstSpringAiModel.policy.UsageLimitPolicy;
import MyFirstSpringAiModel.MyFirstSpringAiModel.repository.ChatMessageRepository;

class ConversationServiceTest {

	private final ChatService chat = mock(ChatService.class);
	private final ChatMessageRepository messages = mock(ChatMessageRepository.class);
	private final FileService files = mock(FileService.class);
	private final UsageLimitPolicy guestPolicy = new GuestUsageLimitPolicy(new LimitProperties(2, 60, 50), Clock.systemUTC());
	private final ConversationService service = new ConversationService(chat, List.of(guestPolicy), messages, files,
			Clock.systemUTC());

	@Test
	void guestGetsReplyAndNothingIsStored() {
		when(chat.ask("guest-g1", "hi")).thenReturn("hello");

		ChatResponse r = service.reply(new ChatIdentity(null, "g1"), "hi", null);

		assertEquals("hello", r.reply());
		assertEquals(1, r.remaining());
		verify(messages, never()).save(any());
	}

	@Test
	void guestIsBlockedAfterLimitWithoutCallingModel() {
		ChatIdentity guest = new ChatIdentity(null, "g1");
		when(chat.ask(any(), any())).thenReturn("ok");
		service.reply(guest, "1", null);
		service.reply(guest, "2", null);

		ApiException e = assertThrows(ApiException.class, () -> service.reply(guest, "3", null));

		assertEquals("SIGNUP_REQUIRED", e.getCode());
		verify(chat, times(2)).ask(any(), any());
	}

	@Test
	void failedModelCallStillCountsForGuests() {
		ChatIdentity guest = new ChatIdentity(null, "g1");
		when(chat.ask(any(), any())).thenThrow(new ChatServiceException("down", new RuntimeException()));

		assertThrows(ChatServiceException.class, () -> service.reply(guest, "1", null));
		assertThrows(ChatServiceException.class, () -> service.reply(guest, "2", null));

		assertEquals("SIGNUP_REQUIRED", assertThrows(ApiException.class, () -> service.reply(guest, "3", null)).getCode());
		verify(chat, times(2)).ask(any(), any());
	}

	@Test
	void failedModelCallKeepsTheUsersPromptSoItCountsAgainstTheDailyLimit() {
		AuthenticatedUser user = new AuthenticatedUser(1L, "a@b.com");
		UsageLimitPolicy userPolicy = mock(UsageLimitPolicy.class);
		when(userPolicy.supports(any())).thenReturn(true);
		when(chat.ask(any(), any())).thenThrow(new ChatServiceException("down", new RuntimeException()));
		ConversationService svc = new ConversationService(chat, List.of(userPolicy), messages, files, Clock.systemUTC());

		assertThrows(ChatServiceException.class, () -> svc.reply(new ChatIdentity(user, null), "hi", null));

		verify(userPolicy).record(any());
		verify(messages, times(1)).save(any(ChatMessage.class)); // the prompt is stored, no bot reply
	}

	@Test
	void rejectedRequestsDoNotCount() {
		ChatIdentity guest = new ChatIdentity(null, "g1");
		assertThrows(ApiException.class, () -> service.reply(guest, "hi", 1L)); // guests cannot attach files
		when(chat.ask(any(), any())).thenReturn("ok");
		assertEquals(1, service.reply(guest, "hi", null).remaining());
	}

	@Test
	void guestCannotAttachFiles() {
		assertThrows(ApiException.class, () -> service.reply(new ChatIdentity(null, "g"), "hi", 1L));
	}

	@Test
	void loggedInUserHistoryIsStoredWithAttachment() {
		AuthenticatedUser user = new AuthenticatedUser(1L, "a@b.com");
		UploadedFile file = new UploadedFile(null, "notes.txt", "secret", Instant.EPOCH);
		UsageLimitPolicy userPolicy = mock(UsageLimitPolicy.class);
		when(userPolicy.supports(any())).thenReturn(true);
		when(userPolicy.remaining(any())).thenReturn(49);
		when(files.find(user, 7L)).thenReturn(file);
		when(chat.ask(any(), any())).thenReturn("answer");
		ConversationService svc = new ConversationService(chat, List.of(userPolicy), messages, files, Clock.systemUTC());

		ChatResponse r = svc.reply(new ChatIdentity(user, null), "summarise", 7L);

		assertEquals(49, r.remaining());
		verify(messages, times(2)).save(any(ChatMessage.class));
		verify(chat).ask(any(), org.mockito.ArgumentMatchers.contains("secret"));
	}

	@Test
	void promptIncludesTruncatedFile() {
		UploadedFile big = new UploadedFile(null, "big.txt", "x".repeat(ConversationService.MAX_FILE_CHARS + 10), Instant.EPOCH);
		String prompt = ConversationService.buildPrompt("q", big);
		assertEquals(true, prompt.contains("(file truncated)"));
		assertEquals("q", ConversationService.buildPrompt("q", null));
	}
}
