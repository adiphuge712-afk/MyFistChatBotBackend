package MyFirstSpringAiModel.MyFirstSpringAiModel.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ResetPasswordRequest(
		@NotBlank(message = "email must not be blank")
		@Email(message = "email is not valid")
		String email,
		@Pattern(regexp = "\\d{6}", message = "code must be 6 digits")
		String otp,
		@NotBlank(message = "password must not be blank")
		@Size(min = 8, max = 72, message = "password must be 8-72 characters")
		String newPassword) {
}
