package MyFirstSpringAiModel.MyFirstSpringAiModel.exception;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import MyFirstSpringAiModel.MyFirstSpringAiModel.dto.ErrorResponse;

@RestControllerAdvice
public class GlobalExceptionHandler {

	private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

	@ExceptionHandler(MethodArgumentNotValidException.class)
	public ResponseEntity<ErrorResponse> handleValidation(MethodArgumentNotValidException e) {
		String detail = e.getBindingResult().getFieldErrors().stream()
				.map(f -> f.getDefaultMessage())
				.findFirst()
				.orElse("Invalid request");
		return ResponseEntity.badRequest().body(new ErrorResponse(detail, "BAD_REQUEST"));
	}

	@ExceptionHandler(ApiException.class)
	public ResponseEntity<ErrorResponse> handleApi(ApiException e) {
		return ResponseEntity.status(e.getStatus()).body(new ErrorResponse(e.getMessage(), e.getCode()));
	}

	@ExceptionHandler(MaxUploadSizeExceededException.class)
	public ResponseEntity<ErrorResponse> handleTooLarge(MaxUploadSizeExceededException e) {
		return ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE)
				.body(new ErrorResponse("File is too large (max 10 MB)", "FILE_TOO_LARGE"));
	}

	/** Malformed JSON and the like; also framework errors such as 404 / 405 / 415 keep their own status. */
	@ExceptionHandler(org.springframework.http.converter.HttpMessageNotReadableException.class)
	public ResponseEntity<ErrorResponse> handleUnreadable(Exception e) {
		return ResponseEntity.badRequest().body(new ErrorResponse("Malformed request body", "BAD_REQUEST"));
	}

	@ExceptionHandler(Exception.class)
	public ResponseEntity<ErrorResponse> handleUnexpected(Exception e) {
		if (e instanceof org.springframework.web.ErrorResponse framework) {
			HttpStatus status = HttpStatus.valueOf(framework.getStatusCode().value());
			return ResponseEntity.status(status).body(new ErrorResponse(status.getReasonPhrase(), status.name()));
		}
		log.error("Unexpected error", e);
		return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
				.body(new ErrorResponse("Something went wrong. Please try again later.", "INTERNAL_ERROR"));
	}

	@ExceptionHandler(ChatServiceException.class)
	public ResponseEntity<ErrorResponse> handleChat(ChatServiceException e) {
		log.error("Chat request failed", e);
		return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(new ErrorResponse(e.getMessage(), "AI_UNAVAILABLE"));
	}
}
