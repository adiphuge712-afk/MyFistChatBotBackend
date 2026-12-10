package MyFirstSpringAiModel.MyFirstSpringAiModel.controllers;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import MyFirstSpringAiModel.MyFirstSpringAiModel.dto.AuthRequest;
import MyFirstSpringAiModel.MyFirstSpringAiModel.dto.AuthResponse;
import MyFirstSpringAiModel.MyFirstSpringAiModel.dto.EmailRequest;
import MyFirstSpringAiModel.MyFirstSpringAiModel.dto.MessageResponse;
import MyFirstSpringAiModel.MyFirstSpringAiModel.dto.ResetPasswordRequest;
import MyFirstSpringAiModel.MyFirstSpringAiModel.dto.VerifyEmailRequest;
import MyFirstSpringAiModel.MyFirstSpringAiModel.service.AuthService;
import MyFirstSpringAiModel.MyFirstSpringAiModel.service.PasswordResetService;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

	private final AuthService authService;
	private final PasswordResetService passwordResetService;

	public AuthController(AuthService authService, PasswordResetService passwordResetService) {
		this.authService = authService;
		this.passwordResetService = passwordResetService;
	}

	@PostMapping("/register")
	public ResponseEntity<MessageResponse> register(@Valid @RequestBody AuthRequest request) {
		authService.register(request.email(), request.password());
		return ResponseEntity.status(HttpStatus.ACCEPTED)
				.body(new MessageResponse("Check your email for a link to verify your account."));
	}

	@PostMapping("/verify-email")
	public ResponseEntity<AuthResponse> verifyEmail(@Valid @RequestBody VerifyEmailRequest request) {
		return ResponseEntity.ok(authService.verifyEmail(request.token()));
	}

	@PostMapping("/resend-verification")
	public ResponseEntity<MessageResponse> resendVerification(@Valid @RequestBody EmailRequest request) {
		authService.resendVerification(request.email());
		return ResponseEntity.status(HttpStatus.ACCEPTED)
				.body(new MessageResponse("If that account needs verification, a new link is on its way."));
	}

	@PostMapping("/login")
	public ResponseEntity<AuthResponse> login(@Valid @RequestBody AuthRequest request) {
		return ResponseEntity.ok(authService.login(request.email(), request.password()));
	}

	@PostMapping("/forgot-password")
	public ResponseEntity<MessageResponse> forgotPassword(@Valid @RequestBody EmailRequest request) {
		passwordResetService.requestCode(request.email());
		return ResponseEntity.status(HttpStatus.ACCEPTED)
				.body(new MessageResponse("If an account exists for that email, a 6-digit code is on its way."));
	}

	@PostMapping("/reset-password")
	public ResponseEntity<Void> resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
		passwordResetService.reset(request.email(), request.otp(), request.newPassword());
		return ResponseEntity.noContent().build();
	}

	/** Tokens are stateless, so there is nothing to revoke server-side; the client discards its token. */
	@PostMapping("/logout")
	public ResponseEntity<Void> logout() {
		return ResponseEntity.noContent().build();
	}
}
