package MyFirstSpringAiModel.MyFirstSpringAiModel.entity;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

@Entity
@Table(indexes = @Index(columnList = "userId"))
public class ChatMessage {

	public static final String USER = "user";
	public static final String BOT = "bot";

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false)
	private Long userId;

	@Column(nullable = false)
	private String sender;

	@Column(nullable = false, columnDefinition = "TEXT")
	private String text;

	private String attachmentName;

	@Column(nullable = false)
	private Instant createdAt;

	protected ChatMessage() {
	}

	public ChatMessage(Long userId, String sender, String text, String attachmentName, Instant createdAt) {
		this.userId = userId;
		this.sender = sender;
		this.text = text;
		this.attachmentName = attachmentName;
		this.createdAt = createdAt;
	}

	public String getSender() { return sender; }
	public String getText() { return text; }
	public String getAttachmentName() { return attachmentName; }
}
