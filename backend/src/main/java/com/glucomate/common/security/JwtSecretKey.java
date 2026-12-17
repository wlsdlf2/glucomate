package com.glucomate.common.security;

import java.nio.charset.StandardCharsets;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

/**
 * Access 토큰 서명용 HS256 비밀키. 값은 환경 변수(JWT_SECRET)로만 받는다.
 */
public final class JwtSecretKey {

	/** HS256은 256비트(32바이트) 이상의 키가 필요하다 */
	public static final int MIN_BYTES = 32;

	private JwtSecretKey() {
	}

	/**
	 * 32바이트보다 짧으면 거부한다. 예외 메시지에 키 값을 넣지 않는다.
	 */
	public static SecretKey from(String secret) {
		if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < MIN_BYTES) {
			throw new IllegalArgumentException("JWT 비밀키(JWT_SECRET)는 " + MIN_BYTES + "바이트 이상이어야 해요.");
		}
		return new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
	}

}
