package MyFirstSpringAiModel.MyFirstSpringAiModel.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record EmailRequest(
		@NotBlank(message = "email must not be blank")
		@Email(message = "email is not valid")
		String email) {
}
