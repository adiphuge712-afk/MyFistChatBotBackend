package MyFirstSpringAiModel.MyFirstSpringAiModel.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param guestPrompts      free prompts per guest session
 * @param guestIpPrompts    free prompts per network address per UTC day, across all guest sessions
 * @param userDailyPrompts  prompts per signed-in user per UTC day
 */
@ConfigurationProperties(prefix = "app.limits")
public record LimitProperties(int guestPrompts, int guestIpPrompts, int userDailyPrompts) {
}
