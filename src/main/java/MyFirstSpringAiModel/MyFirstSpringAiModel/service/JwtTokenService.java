package MyFirstSpringAiModel.MyFirstSpringAiModel.service;

import java.nio.charset.StandardCharsets;
import java.text.ParseException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Service;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.JWSSigner;
import com.nimbusds.jose.JWSVerifier;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jose.crypto.MACVerifier;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;

import MyFirstSpringAiModel.MyFirstSpringAiModel.config.AuthProperties;
import MyFirstSpringAiModel.MyFirstSpringAiModel.security.AuthenticatedUser;

/**
 * Stateless HS256 JSON Web Tokens: nothing is stored server-side, so verifying a request needs no database
 * lookup. The flip side is that a token cannot be revoked before it expires, hence the short lifetime.
 */
@Service
public class JwtTokenService implements TokenService {

	static final String ISSUER = "chatbot-backend";
	static final int MIN_SECRET_BYTES = 32;

	private final JWSSigner signer;
	private final JWSVerifier verifier;
	private final Duration ttl;
	private final Clock clock;

	public JwtTokenService(AuthProperties props, Clock clock) {
		String secret = props.jwtSecret();
		byte[] key = secret == null ? new byte[0] : secret.getBytes(StandardCharsets.UTF_8);
		if (key.length < MIN_SECRET_BYTES) {
			throw new IllegalStateException(
					"JWT_SECRET (app.auth.jwt-secret) must be set and at least " + MIN_SECRET_BYTES + " characters long");
		}
		try {
			this.signer = new MACSigner(key);
			this.verifier = new MACVerifier(key);
		} catch (JOSEException e) {
			throw new IllegalStateException("Invalid JWT secret", e);
		}
		this.ttl = Duration.ofMinutes(props.tokenTtlMinutes());
		this.clock = clock;
	}

	@Override
	public String issue(AuthenticatedUser user) {
		Instant now = clock.instant();
		JWTClaimsSet claims = new JWTClaimsSet.Builder()
				.issuer(ISSUER)
				.subject(String.valueOf(user.id()))
				.claim("email", user.email())
				.issueTime(Date.from(now))
				.expirationTime(Date.from(now.plus(ttl)))
				.jwtID(UUID.randomUUID().toString())
				.build();
		try {
			SignedJWT jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), claims);
			jwt.sign(signer);
			return jwt.serialize();
		} catch (JOSEException e) {
			throw new IllegalStateException("Could not sign token", e);
		}
	}

	@Override
	public Optional<AuthenticatedUser> resolve(String token) {
		try {
			SignedJWT jwt = SignedJWT.parse(token);
			// Only ever accept the one algorithm we sign with (rules out "alg: none" and algorithm-swap attacks).
			if (!JWSAlgorithm.HS256.equals(jwt.getHeader().getAlgorithm()) || !jwt.verify(verifier)) {
				return Optional.empty();
			}
			JWTClaimsSet claims = jwt.getJWTClaimsSet();
			Date expiry = claims.getExpirationTime();
			if (!ISSUER.equals(claims.getIssuer()) || expiry == null || !expiry.toInstant().isAfter(clock.instant())) {
				return Optional.empty();
			}
			return Optional.of(new AuthenticatedUser(Long.valueOf(claims.getSubject()), claims.getStringClaim("email")));
		} catch (ParseException | JOSEException | NumberFormatException e) {
			return Optional.empty();
		}
	}
}
