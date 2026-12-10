package MyFirstSpringAiModel.MyFirstSpringAiModel.ratelimit;

import org.springframework.http.HttpStatus;
import org.springframework.web.servlet.HandlerInterceptor;

import MyFirstSpringAiModel.MyFirstSpringAiModel.exception.ApiException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/** Slows down password guessing and sign-up spam by limiting auth calls per client address. */
public class AuthRateLimitInterceptor implements HandlerInterceptor {

	private final FixedWindowRateLimiter limiter;

	public AuthRateLimitInterceptor(FixedWindowRateLimiter limiter) {
		this.limiter = limiter;
	}

	@Override
	public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
		if (!limiter.tryAcquire(request.getRemoteAddr())) {
			throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "RATE_LIMITED",
					"Too many attempts. Please wait a minute and try again.");
		}
		return true;
	}
}
