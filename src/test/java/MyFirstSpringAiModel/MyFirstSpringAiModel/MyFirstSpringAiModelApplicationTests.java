package MyFirstSpringAiModel.MyFirstSpringAiModel;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import MyFirstSpringAiModel.MyFirstSpringAiModel.exception.ChatServiceException;
import MyFirstSpringAiModel.MyFirstSpringAiModel.mail.EmailSender;
import MyFirstSpringAiModel.MyFirstSpringAiModel.service.ChatService;

/**
 * Whole application on an in-memory H2 database in PostgreSQL mode. Only the two outside systems are replaced:
 * the LLM call and the email sender (so no real mail is ever sent; the tests read the codes from the captured mail).
 */
@SpringBootTest(properties = {
		"OpenAi_Api_Key=test-key",
		"spring.datasource.url=jdbc:h2:mem:chat;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
		"spring.datasource.username=sa",
		"spring.datasource.password=",
		"app.auth.jwt-secret=integration-test-secret-at-least-32-chars",
		"app.mail.enabled=false",
		"app.mail.resend-cooldown-seconds=0",
		"app.rate-limit.auth-per-minute=1000",
		"app.limits.guest-prompts=2",
		"app.limits.user-daily-prompts=3"
})
class MyFirstSpringAiModelApplicationTests {

	private static final Pattern LINK_TOKEN = Pattern.compile("verify-email\\?token=(\\S+)");
	private static final Pattern OTP = Pattern.compile("\\b(\\d{6})\\b");

	@Autowired
	WebApplicationContext context;

	@MockitoBean
	ChatService chatService;

	@MockitoBean
	EmailSender emailSender;

	MockMvc mvc;

	@BeforeEach
	void setUp() {
		mvc = MockMvcBuilders.webAppContextSetup(context).build();
		when(chatService.ask(anyString(), anyString())).thenReturn("pong");
	}

	// ---- helpers -------------------------------------------------------------------------------------------

	private static String json(String email, String password) {
		return "{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}";
	}

	/** Returns the body of the most recent email sent to the address. */
	private String lastMailBody(String to) {
		ArgumentCaptor<String> body = ArgumentCaptor.forClass(String.class);
		verify(emailSender, atLeastOnce()).send(eq(to), anyString(), body.capture());
		List<String> all = body.getAllValues();
		return all.get(all.size() - 1);
	}

	private String extract(Pattern pattern, String text) {
		Matcher m = pattern.matcher(text);
		assertTrue(m.find(), "expected " + pattern + " in: " + text);
		return m.group(1);
	}

	private void register(String email, String password) throws Exception {
		mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(json(email, password)))
				.andExpect(status().isAccepted());
	}

	/** Registers, follows the emailed link, and returns the JWT the verification page receives. */
	private String registerAndVerify(String email) throws Exception {
		register(email, "password1");
		String linkToken = extract(LINK_TOKEN, lastMailBody(email));
		String body = mvc.perform(post("/api/auth/verify-email").contentType(MediaType.APPLICATION_JSON)
				.content("{\"token\":\"" + linkToken + "\"}"))
				.andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
		return body.replaceAll(".*\"token\":\"([^\"]+)\".*", "$1");
	}

	private RequestPostProcessor bearer(String token) {
		return req -> {
			req.addHeader("Authorization", "Bearer " + token);
			return req;
		};
	}

	// ---- guest chat ----------------------------------------------------------------------------------------

	@Test
	void guestIsSentToSignupAfterTheFreeLimit() throws Exception {
		String body = "{\"message\":\"hi\",\"conversationId\":\"guest-flow\"}";
		for (int i = 1; i >= 0; i--) {
			mvc.perform(post("/api/chat").contentType(MediaType.APPLICATION_JSON).content(body))
					.andExpect(status().isOk()).andExpect(jsonPath("$.remaining").value(i));
		}
		mvc.perform(post("/api/chat").contentType(MediaType.APPLICATION_JSON).content(body))
				.andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("SIGNUP_REQUIRED"));
	}

	// ---- signup + email verification -----------------------------------------------------------------------

	@Test
	void signupSendsALinkAndLoginOnlyWorksAfterClickingIt() throws Exception {
		String email = "flow@example.com";
		register(email, "password1");

		// no token is handed out at signup, and login is refused until the email is verified
		mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(json(email, "password1")))
				.andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("EMAIL_NOT_VERIFIED"));

		String mail = lastMailBody(email);
		assertTrue(mail.contains("http://localhost:5173/verify-email?token="), mail);
		String linkToken = extract(LINK_TOKEN, mail);

		// clicking the link verifies the account and signs the user in
		String verified = mvc.perform(post("/api/auth/verify-email").contentType(MediaType.APPLICATION_JSON)
				.content("{\"token\":\"" + linkToken + "\"}"))
				.andExpect(status().isOk()).andExpect(jsonPath("$.email").value(email))
				.andReturn().getResponse().getContentAsString();
		String jwt = verified.replaceAll(".*\"token\":\"([^\"]+)\".*", "$1");
		mvc.perform(get("/api/history").with(bearer(jwt))).andExpect(status().isOk());

		// the link is single-use
		mvc.perform(post("/api/auth/verify-email").contentType(MediaType.APPLICATION_JSON)
				.content("{\"token\":\"" + linkToken + "\"}"))
				.andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_TOKEN"));

		// and normal login now succeeds
		mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(json(email, "password1")))
				.andExpect(status().isOk()).andExpect(jsonPath("$.token").exists());
	}

	@Test
	void aBogusVerificationLinkIsRejected() throws Exception {
		mvc.perform(post("/api/auth/verify-email").contentType(MediaType.APPLICATION_JSON).content("{\"token\":\"nope\"}"))
				.andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_TOKEN"));
	}

	@Test
	void duplicateSignupIsRefusedOnceVerifiedAndResendWorksBefore() throws Exception {
		String email = "dup@example.com";
		register(email, "password1");
		mvc.perform(post("/api/auth/resend-verification").contentType(MediaType.APPLICATION_JSON)
				.content("{\"email\":\"" + email + "\"}")).andExpect(status().isAccepted());
		String newest = extract(LINK_TOKEN, lastMailBody(email));

		mvc.perform(post("/api/auth/verify-email").contentType(MediaType.APPLICATION_JSON)
				.content("{\"token\":\"" + newest + "\"}")).andExpect(status().isOk());

		mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(json(email, "password1")))
				.andExpect(status().isConflict());
	}

	@Test
	void resendForAnUnknownAddressLooksTheSameAndSendsNothing() throws Exception {
		mvc.perform(post("/api/auth/resend-verification").contentType(MediaType.APPLICATION_JSON)
				.content("{\"email\":\"ghost@example.com\"}")).andExpect(status().isAccepted());
		verify(emailSender, org.mockito.Mockito.never()).send(eq("ghost@example.com"), anyString(), anyString());
	}

	// ---- forgot password -----------------------------------------------------------------------------------

	@Test
	void forgotPasswordEmailsAnOtpThatResetsThePassword() throws Exception {
		String email = "reset@example.com";
		registerAndVerify(email);

		mvc.perform(post("/api/auth/forgot-password").contentType(MediaType.APPLICATION_JSON)
				.content("{\"email\":\"" + email + "\"}")).andExpect(status().isAccepted());
		String otp = extract(OTP, lastMailBody(email));

		mvc.perform(post("/api/auth/reset-password").contentType(MediaType.APPLICATION_JSON)
				.content("{\"email\":\"" + email + "\",\"otp\":\"" + otp + "\",\"newPassword\":\"brand-new-pass\"}"))
				.andExpect(status().isNoContent());

		mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(json(email, "password1")))
				.andExpect(status().isUnauthorized());
		mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(json(email, "brand-new-pass")))
				.andExpect(status().isOk());

		// the code cannot be used twice
		mvc.perform(post("/api/auth/reset-password").contentType(MediaType.APPLICATION_JSON)
				.content("{\"email\":\"" + email + "\",\"otp\":\"" + otp + "\",\"newPassword\":\"another-pass1\"}"))
				.andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_CODE"));
	}

	@Test
	void wrongOtpGuessesLockTheCodeEvenForTheRightCode() throws Exception {
		String email = "lock@example.com";
		registerAndVerify(email);
		mvc.perform(post("/api/auth/forgot-password").contentType(MediaType.APPLICATION_JSON)
				.content("{\"email\":\"" + email + "\"}")).andExpect(status().isAccepted());
		String otp = extract(OTP, lastMailBody(email));
		String wrong = otp.equals("000000") ? "111111" : "000000";

		for (int i = 0; i < 5; i++) {
			mvc.perform(post("/api/auth/reset-password").contentType(MediaType.APPLICATION_JSON)
					.content("{\"email\":\"" + email + "\",\"otp\":\"" + wrong + "\",\"newPassword\":\"brand-new-pass\"}"))
					.andExpect(status().isBadRequest());
		}
		mvc.perform(post("/api/auth/reset-password").contentType(MediaType.APPLICATION_JSON)
				.content("{\"email\":\"" + email + "\",\"otp\":\"" + otp + "\",\"newPassword\":\"brand-new-pass\"}"))
				.andExpect(status().isBadRequest());
		mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(json(email, "brand-new-pass")))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void forgotPasswordForAnUnknownAddressLooksTheSameAndSendsNothing() throws Exception {
		mvc.perform(post("/api/auth/forgot-password").contentType(MediaType.APPLICATION_JSON)
				.content("{\"email\":\"nobody@example.com\"}"))
				.andExpect(status().isAccepted())
				.andExpect(jsonPath("$.message").value("If an account exists for that email, a 6-digit code is on its way."));
		verify(emailSender, org.mockito.Mockito.never()).send(eq("nobody@example.com"), anyString(), anyString());
	}

	@Test
	void malformedOtpIsRejectedByValidation() throws Exception {
		mvc.perform(post("/api/auth/reset-password").contentType(MediaType.APPLICATION_JSON)
				.content("{\"email\":\"a@b.com\",\"otp\":\"12ab\",\"newPassword\":\"brand-new-pass\"}"))
				.andExpect(status().isBadRequest());
	}

	@Test
	void resettingThePasswordAlsoVerifiesAnUnverifiedAccount() throws Exception {
		String email = "unverified-reset@example.com";
		register(email, "password1");
		mvc.perform(post("/api/auth/forgot-password").contentType(MediaType.APPLICATION_JSON)
				.content("{\"email\":\"" + email + "\"}")).andExpect(status().isAccepted());
		String otp = extract(OTP, lastMailBody(email));

		mvc.perform(post("/api/auth/reset-password").contentType(MediaType.APPLICATION_JSON)
				.content("{\"email\":\"" + email + "\",\"otp\":\"" + otp + "\",\"newPassword\":\"brand-new-pass\"}"))
				.andExpect(status().isNoContent());

		mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(json(email, "brand-new-pass")))
				.andExpect(status().isOk());
	}

	// ---- signed-in features ---------------------------------------------------------------------------------

	@Test
	void signedInUserGetsHistoryFilesAndADailyLimit() throws Exception {
		RequestPostProcessor asUser = bearer(registerAndVerify("it@example.com"));

		String fileJson = mvc.perform(multipart("/api/files")
				.file(new MockMultipartFile("file", "notes.md", "text/plain", "project secret".getBytes()))
				.with(asUser)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
		String fileId = fileJson.replaceAll(".*\"id\":(\\d+).*", "$1");

		mvc.perform(post("/api/chat").with(asUser).contentType(MediaType.APPLICATION_JSON)
				.content("{\"message\":\"summarise\",\"fileId\":" + fileId + "}"))
				.andExpect(status().isOk()).andExpect(jsonPath("$.remaining").value(2));

		mvc.perform(get("/api/history").with(asUser))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(2))
				.andExpect(jsonPath("$[0].attachmentName").value("notes.md"))
				.andExpect(jsonPath("$[1].text").value("pong"));

		for (int i = 0; i < 2; i++) {
			mvc.perform(post("/api/chat").with(asUser).contentType(MediaType.APPLICATION_JSON)
					.content("{\"message\":\"again\"}")).andExpect(status().isOk());
		}
		mvc.perform(post("/api/chat").with(asUser).contentType(MediaType.APPLICATION_JSON)
				.content("{\"message\":\"one too many\"}"))
				.andExpect(status().isTooManyRequests()).andExpect(jsonPath("$.code").value("DAILY_LIMIT"));
	}

	@Test
	void failedRepliesStillUseUpTheDailyLimit() throws Exception {
		RequestPostProcessor asUser = bearer(registerAndVerify("fail@example.com"));
		when(chatService.ask(anyString(), anyString())).thenThrow(new ChatServiceException("down", new RuntimeException()));

		for (int i = 0; i < 3; i++) {
			mvc.perform(post("/api/chat").with(asUser).contentType(MediaType.APPLICATION_JSON)
					.content("{\"message\":\"try\"}")).andExpect(status().isBadGateway());
		}
		mvc.perform(post("/api/chat").with(asUser).contentType(MediaType.APPLICATION_JSON)
				.content("{\"message\":\"try\"}"))
				.andExpect(status().isTooManyRequests()).andExpect(jsonPath("$.code").value("DAILY_LIMIT"));
	}

	@Test
	void tamperedOrForeignTokensAreRejected() throws Exception {
		String token = registerAndVerify("jwt@example.com");

		mvc.perform(get("/api/history").with(bearer(token))).andExpect(status().isOk());
		mvc.perform(get("/api/history").with(bearer(token + "x")))
				.andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
		mvc.perform(get("/api/history").with(bearer("not-a-token"))).andExpect(status().isUnauthorized());
		mvc.perform(post("/api/auth/logout")).andExpect(status().isNoContent());
	}

	@Test
	void guestsCannotUseFilesOrHistory() throws Exception {
		mvc.perform(post("/api/chat").contentType(MediaType.APPLICATION_JSON)
				.content("{\"message\":\"hi\",\"fileId\":1}")).andExpect(status().isUnauthorized());
		mvc.perform(get("/api/history")).andExpect(status().isUnauthorized());
	}

	@Test
	void actuatorHealthIsExposedAndDatabaseBacked() throws Exception {
		mvc.perform(get("/actuator/health")).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("UP"));
		mvc.perform(get("/actuator/env")).andExpect(status().isNotFound());
	}

	@Test
	void healthEndpointIsUp() throws Exception {
		mvc.perform(get("/")).andExpect(status().isOk()).andExpect(content().string(org.hamcrest.Matchers.containsString("Tested Ok")));
	}
}
