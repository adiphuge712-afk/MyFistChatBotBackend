package MyFirstSpringAiModel.MyFirstSpringAiModel.controllers;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import MyFirstSpringAiModel.MyFirstSpringAiModel.exception.GlobalExceptionHandler;
import MyFirstSpringAiModel.MyFirstSpringAiModel.service.ConversationService;

class ErrorHandlingTest {

	private final ConversationService conversations = mock(ConversationService.class);
	private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new AiControllers(conversations))
			.setControllerAdvice(new GlobalExceptionHandler()).build();

	@Test
	void unexpectedExceptionsReturnAGenericMessageWithoutLeakingDetails() throws Exception {
		when(conversations.reply(any(), any(), any())).thenThrow(new IllegalStateException("db password is hunter2"));

		mvc.perform(post("/api/chat").contentType(MediaType.APPLICATION_JSON).content("{\"message\":\"hi\"}"))
				.andExpect(status().isInternalServerError())
				.andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
				.andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("hunter2"))));
	}

	@Test
	void malformedJsonIsBadRequest() throws Exception {
		mvc.perform(post("/api/chat").contentType(MediaType.APPLICATION_JSON).content("{not json"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("BAD_REQUEST"));
	}

	@Test
	void frameworkErrorsKeepTheirOwnStatus() throws Exception {
		mvc.perform(get("/api/chat")).andExpect(status().isMethodNotAllowed());
	}
}
