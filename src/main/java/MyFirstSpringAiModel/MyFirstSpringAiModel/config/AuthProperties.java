package MyFirstSpringAiModel.MyFirstSpringAiModel.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param tokenTtlMinutes how long a login token stays valid
 * @param jwtSecret       HMAC signing key, at least 32 characters; keep it secret and out of git
 */
@ConfigurationProperties(prefix = "app.auth")
public record AuthProperties(int tokenTtlMinutes, String jwtSecret) {
}
