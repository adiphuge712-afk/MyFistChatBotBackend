package MyFirstSpringAiModel.MyFirstSpringAiModel.entity;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

@Entity
public class UploadedFile {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false)
	private Long userId;

	@Column(nullable = false)
	private String filename;

	@Column(nullable = false, columnDefinition = "TEXT")
	private String content;

	@Column(nullable = false)
	private Instant createdAt;

	protected UploadedFile() {
	}

	public UploadedFile(Long userId, String filename, String content, Instant createdAt) {
		this.userId = userId;
		this.filename = filename;
		this.content = content;
		this.createdAt = createdAt;
	}

	public Long getId() { return id; }
	public String getFilename() { return filename; }
	public String getContent() { return content; }
}
