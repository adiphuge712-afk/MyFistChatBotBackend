package MyFirstSpringAiModel.MyFirstSpringAiModel.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AuthRequest(
		@NotBlank(message = "email must not be blank")
		@Email(message = "email is not valid")
		String email,
		@NotBlank(message = "password must not be blank")
		@Size(min = 8, max = 72, message = "password must be 8-72 characters")
		String password) {
}
