package MyFirstSpringAiModel.MyFirstSpringAiModel.entity;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "users")
public class User {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(unique = true, nullable = false)
	private String email;

	@Column(nullable = false)
	private String passwordHash;

	@Column(nullable = false)
	private Instant createdAt;

	/** The column default keeps accounts that existed before email verification working (they count as verified). */
	@Column(nullable = false, columnDefinition = "boolean default true")
	private boolean emailVerified;

	protected User() {
	}

	public User(String email, String passwordHash, Instant createdAt, boolean emailVerified) {
		this.email = email;
		this.passwordHash = passwordHash;
		this.createdAt = createdAt;
		this.emailVerified = emailVerified;
	}

	public Long getId() { return id; }
	public String getEmail() { return email; }
	public String getPasswordHash() { return passwordHash; }
	public Instant getCreatedAt() { return createdAt; }
	public boolean isEmailVerified() { return emailVerified; }

	public void markEmailVerified() { this.emailVerified = true; }
	public void changePasswordHash(String passwordHash) { this.passwordHash = passwordHash; }
}
