package MyFirstSpringAiModel.MyFirstSpringAiModel.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record VerifyEmailRequest(
		@NotBlank(message = "token must not be blank")
		@Size(max = 200, message = "token is too long")
		String token) {
}
