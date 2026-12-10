package MyFirstSpringAiModel.MyFirstSpringAiModel.security;

import java.util.Optional;

public final class BearerTokens {

	private static final String PREFIX = "Bearer ";

	private BearerTokens() {
	}

	/** Returns the token from an "Authorization: Bearer x" header, or empty if absent/malformed. */
	public static Optional<String> extract(String header) {
		if (header == null || !header.startsWith(PREFIX) || header.length() == PREFIX.length()) {
			return Optional.empty();
		}
		return Optional.of(header.substring(PREFIX.length()).trim());
	}
}
