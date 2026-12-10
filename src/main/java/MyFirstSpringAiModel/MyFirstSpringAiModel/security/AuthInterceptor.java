package MyFirstSpringAiModel.MyFirstSpringAiModel.security;

import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import MyFirstSpringAiModel.MyFirstSpringAiModel.exception.ApiException;
import MyFirstSpringAiModel.MyFirstSpringAiModel.service.TokenService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Optional authentication: no header means guest; a header with an invalid or expired token is rejected
 * so the client knows to drop it.
 */
@Component
public class AuthInterceptor implements HandlerInterceptor {

	public static final String CURRENT_USER = "currentUser";

	private final TokenService tokenService;

	public AuthInterceptor(TokenService tokenService) {
		this.tokenService = tokenService;
	}

	@Override
	public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
		String header = request.getHeader("Authorization");
		if (header == null) {
			return true;
		}
		String token = BearerTokens.extract(header)
				.orElseThrow(() -> ApiException.unauthorized("Malformed Authorization header"));
		AuthenticatedUser user = tokenService.resolve(token)
				.orElseThrow(() -> ApiException.unauthorized("Session expired"));
		request.setAttribute(CURRENT_USER, user);
		return true;
	}
}
