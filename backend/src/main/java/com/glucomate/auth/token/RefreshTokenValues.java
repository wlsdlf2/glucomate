package com.glucomate.auth.token;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

/**
 * Refresh 토큰 원문(무작위 256비트)을 만들고, 저장용 SHA-256 해시를 구한다.
 */
public final class RefreshTokenValues {

	private static final SecureRandom RANDOM = new SecureRandom();

	private RefreshTokenValues() {
	}

	public static String newRaw() {
		var bytes = new byte[32];
		RANDOM.nextBytes(bytes);
		return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
	}

	public static String hash(String raw) {
		try {
			var digest = MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8));
			return HexFormat.of().formatHex(digest);
		}
		catch (NoSuchAlgorithmException ex) {
			throw new IllegalStateException("SHA-256을 쓸 수 없음", ex);
		}
	}

}
