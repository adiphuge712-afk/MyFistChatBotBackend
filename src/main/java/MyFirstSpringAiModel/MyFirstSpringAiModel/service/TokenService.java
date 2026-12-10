package MyFirstSpringAiModel.MyFirstSpringAiModel.service;

import java.util.Optional;

import MyFirstSpringAiModel.MyFirstSpringAiModel.security.AuthenticatedUser;

/** Issues and verifies login tokens. Callers do not care how tokens are built. */
public interface TokenService {

	String issue(AuthenticatedUser user);

	/** Returns the user if the token is genuine and unexpired, otherwise empty. */
	Optional<AuthenticatedUser> resolve(String token);
}
