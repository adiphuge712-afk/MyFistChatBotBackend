package MyFirstSpringAiModel.MyFirstSpringAiModel.service;

import MyFirstSpringAiModel.MyFirstSpringAiModel.security.AuthenticatedUser;

/**
 * Who is chatting: a signed-in user, or an anonymous guest identified by a client-generated id and the
 * network address the request came from.
 */
public record ChatIdentity(AuthenticatedUser user, String guestId, String clientIp) {

	public static final String GUEST_PREFIX = "guest-";

	public ChatIdentity(AuthenticatedUser user, String guestId) {
		this(user, guestId, null);
	}

	public boolean isGuest() {
		return user == null;
	}

	/** Key for the model's conversation memory; prefixed so a guest can never address a user's memory. */
	public String memoryKey() {
		if (user != null) {
			return "user-" + user.id();
		}
		return GUEST_PREFIX + ((guestId == null || guestId.isBlank()) ? "default" : guestId);
	}
}
