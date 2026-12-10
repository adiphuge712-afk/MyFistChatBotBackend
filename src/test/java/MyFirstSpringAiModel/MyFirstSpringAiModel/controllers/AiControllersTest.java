package MyFirstSpringAiModel.MyFirstSpringAiModel.controllers;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import MyFirstSpringAiModel.MyFirstSpringAiModel.dto.ChatResponse;
import MyFirstSpringAiModel.MyFirstSpringAiModel.exception.ApiException;
import MyFirstSpringAiModel.MyFirstSpringAiModel.exception.ChatServiceException;
import MyFirstSpringAiModel.MyFirstSpringAiModel.exception.GlobalExceptionHandler;
import MyFirstSpringAiModel.MyFirstSpringAiModel.service.ConversationService;

class AiControllersTest {

	private final ConversationService conversations = mock(ConversationService.class);
	private MockMvc mvc;

	@BeforeEach
	void setUp() {
		mvc = MockMvcBuilders.standaloneSetup(new AiControllers(conversations))
				.setControllerAdvice(new GlobalExceptionHandler())
				.build();
	}

	@Test
	void healthReturnsOk() throws Exception {
		mvc.perform(get("/")).andExpect(status().isOk());
	}

	@Test
	void chatReturnsReplyAndRemaining() throws Exception {
		when(conversations.reply(any(), eq("hi"), isNull())).thenReturn(new ChatResponse("hello", 19));

		mvc.perform(post("/api/chat").contentType(MediaType.APPLICATION_JSON)
				.content("{\"message\":\"hi\",\"conversationId\":\"c1\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.reply").value("hello"))
				.andExpect(jsonPath("$.remaining").value(19));
	}

	@Test
	void blankMessageIsBadRequest() throws Exception {
		mvc.perform(post("/api/chat").contentType(MediaType.APPLICATION_JSON)
				.content("{\"message\":\"  \"}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.error").exists());
	}

	@Test
	void guestLimitIsForbiddenWithSignupCode() throws Exception {
		when(conversations.reply(any(), any(), any()))
				.thenThrow(new ApiException(HttpStatus.FORBIDDEN, "SIGNUP_REQUIRED", "sign up"));

		mvc.perform(post("/api/chat").contentType(MediaType.APPLICATION_JSON)
				.content("{\"message\":\"hi\"}"))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("SIGNUP_REQUIRED"));
	}

	@Test
	void providerFailureIsBadGateway() throws Exception {
		when(conversations.reply(any(), any(), any())).thenThrow(new ChatServiceException("down", new RuntimeException()));

		mvc.perform(post("/api/chat").contentType(MediaType.APPLICATION_JSON)
				.content("{\"message\":\"hi\"}"))
				.andExpect(status().isBadGateway())
				.andExpect(jsonPath("$.error").value("down"));
	}
}
