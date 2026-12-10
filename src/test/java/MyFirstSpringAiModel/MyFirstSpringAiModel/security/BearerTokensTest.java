package MyFirstSpringAiModel.MyFirstSpringAiModel.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;

import org.junit.jupiter.api.Test;

class BearerTokensTest {

	@Test
	void extractsBearerToken() {
		assertEquals(Optional.of("abc"), BearerTokens.extract("Bearer abc"));
	}

	@Test
	void rejectsMissingOrMalformedHeader() {
		assertTrue(BearerTokens.extract(null).isEmpty());
		assertTrue(BearerTokens.extract("Basic abc").isEmpty());
		assertTrue(BearerTokens.extract("Bearer ").isEmpty());
	}
}
