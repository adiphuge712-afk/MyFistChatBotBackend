package MyFirstSpringAiModel.MyFirstSpringAiModel.repository;

import java.time.Instant;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import MyFirstSpringAiModel.MyFirstSpringAiModel.entity.ChatMessage;

public interface ChatMessageRepository extends JpaRepository<ChatMessage, Long> {

	List<ChatMessage> findByUserIdOrderByIdAsc(Long userId);

	long countByUserIdAndSenderAndCreatedAtGreaterThanEqual(Long userId, String sender, Instant since);
}
