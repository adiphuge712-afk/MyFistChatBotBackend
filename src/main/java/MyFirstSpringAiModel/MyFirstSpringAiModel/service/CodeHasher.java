package MyFirstSpringAiModel.MyFirstSpringAiModel.service;

import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.stereotype.Component;

import MyFirstSpringAiModel.MyFirstSpringAiModel.config.AuthProperties;

/**
 * Hashes one-time secrets before they are stored. Link tokens are 256-bit random, so a plain SHA-256 is enough.
 * A 6-digit OTP has only a million possibilities, so it is HMAC'd with the server secret: a leaked database alone
 * cannot be used to recover it.
 */
@Component
public class CodeHasher {

	private final byte[] secret;

	public CodeHasher(AuthProperties props) {
		this.secret = props.jwtSecret().getBytes(StandardCharsets.UTF_8);
	}

	public String hashToken(String token) {
		try {
			return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8)));
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException(e);
		}
	}

	public String hashOtp(Long userId, String otp) {
		try {
			Mac mac = Mac.getInstance("HmacSHA256");
			mac.init(new SecretKeySpec(secret, "HmacSHA256"));
			return HexFormat.of().formatHex(mac.doFinal(("otp:" + userId + ":" + otp).getBytes(StandardCharsets.UTF_8)));
		} catch (NoSuchAlgorithmException | InvalidKeyException e) {
			throw new IllegalStateException(e);
		}
	}

	public static boolean matches(String a, String b) {
		return MessageDigest.isEqual(a.getBytes(StandardCharsets.UTF_8), b.getBytes(StandardCharsets.UTF_8));
	}
}
