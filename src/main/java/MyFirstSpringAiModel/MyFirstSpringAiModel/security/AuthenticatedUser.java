package MyFirstSpringAiModel.MyFirstSpringAiModel.security;

/** The signed-in caller as proven by a valid token: enough to identify them without touching the database. */
public record AuthenticatedUser(Long id, String email) {
}
