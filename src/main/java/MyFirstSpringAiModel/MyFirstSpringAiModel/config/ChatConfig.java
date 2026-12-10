package MyFirstSpringAiModel.MyFirstSpringAiModel.config;

import java.time.Clock;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.memory.ChatMemoryRepository;
import org.springframework.ai.chat.memory.InMemoryChatMemoryRepository;
import org.springframework.ai.chat.memory.MessageWindowChatMemory;
import org.springframework.ai.chat.memory.repository.jdbc.JdbcChatMemoryRepository;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import MyFirstSpringAiModel.MyFirstSpringAiModel.memory.RoutingChatMemoryRepository;
import MyFirstSpringAiModel.MyFirstSpringAiModel.service.ChatIdentity;

@Configuration
@EnableAsync
@EnableConfigurationProperties({ LimitProperties.class, AuthProperties.class, RateLimitProperties.class,
		AccountMailProperties.class })
public class ChatConfig {

	@Bean
	public ChatMemoryRepository chatMemoryRepository(JdbcChatMemoryRepository jdbcRepository) {
		return new RoutingChatMemoryRepository(ChatIdentity.GUEST_PREFIX, new InMemoryChatMemoryRepository(),
				jdbcRepository);
	}

	@Bean
	public ChatMemory chatMemory(ChatMemoryRepository chatMemoryRepository) {
		return MessageWindowChatMemory.builder().chatMemoryRepository(chatMemoryRepository).build();
	}

	@Bean
	public ChatClient chatClient(ChatClient.Builder builder, ChatMemory chatMemory) {
		return builder
				.defaultAdvisors(MessageChatMemoryAdvisor.builder(chatMemory).build())
				.build();
	}

	@Bean
	public PasswordEncoder passwordEncoder() {
		return new BCryptPasswordEncoder();
	}

	@Bean
	public Clock clock() {
		return Clock.systemUTC();
	}
}
