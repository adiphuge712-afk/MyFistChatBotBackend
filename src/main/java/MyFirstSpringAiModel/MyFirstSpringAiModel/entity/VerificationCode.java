package MyFirstSpringAiModel.MyFirstSpringAiModel.entity;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

/** A one-time secret sent by email. Only a hash is stored, never the link token or the OTP itself. */
@Entity
@Table(indexes = { @Index(columnList = "userId,purpose"), @Index(columnList = "codeHash") })
public class VerificationCode {

	public enum Purpose { VERIFY_EMAIL, RESET_PASSWORD }

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false)
	private Long userId;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private Purpose purpose;

	@Column(nullable = false)
	private String codeHash;

	@Column(nullable = false)
	private Instant expiresAt;

	@Column(nullable = false)
	private Instant createdAt;

	@Column(nullable = false)
	private int attempts;

	protected VerificationCode() {
	}

	public VerificationCode(Long userId, Purpose purpose, String codeHash, Instant createdAt, Instant expiresAt) {
		this.userId = userId;
		this.purpose = purpose;
		this.codeHash = codeHash;
		this.createdAt = createdAt;
		this.expiresAt = expiresAt;
	}

	public Long getUserId() { return userId; }
	public String getCodeHash() { return codeHash; }
	public Instant getExpiresAt() { return expiresAt; }
	public Instant getCreatedAt() { return createdAt; }
	public int getAttempts() { return attempts; }

	public void recordAttempt() { this.attempts++; }
}
