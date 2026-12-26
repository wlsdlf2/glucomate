package com.glucomate.auth.apple;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/** 저장할 Apple 토큰의 AES-256-GCM 암호화. 결과는 base64(IV + 암호문) */
public class TokenCipher {

	private static final int IV_LENGTH = 12;

	private final SecretKeySpec key;

	private final SecureRandom random = new SecureRandom();

	public TokenCipher(String base64Key) {
		var bytes = Base64.getDecoder().decode(base64Key.strip());
		if (bytes.length != 32) {
			throw new IllegalStateException("설정값은 base64로 인코딩한 32바이트여야 합니다: glucomate.auth.apple.token-encryption-key");
		}
		this.key = new SecretKeySpec(bytes, "AES");
	}

	public String encrypt(String plain) {
		var iv = new byte[IV_LENGTH];
		random.nextBytes(iv);
		var encrypted = run(Cipher.ENCRYPT_MODE, iv, plain.getBytes(StandardCharsets.UTF_8));
		return Base64.getEncoder()
			.encodeToString(ByteBuffer.allocate(iv.length + encrypted.length).put(iv).put(encrypted).array());
	}

	public String decrypt(String stored) {
		var bytes = ByteBuffer.wrap(Base64.getDecoder().decode(stored));
		var iv = new byte[IV_LENGTH];
		bytes.get(iv);
		var encrypted = new byte[bytes.remaining()];
		bytes.get(encrypted);
		return new String(run(Cipher.DECRYPT_MODE, iv, encrypted), StandardCharsets.UTF_8);
	}

	private byte[] run(int mode, byte[] iv, byte[] input) {
		try {
			var cipher = Cipher.getInstance("AES/GCM/NoPadding");
			cipher.init(mode, key, new GCMParameterSpec(128, iv));
			return cipher.doFinal(input);
		}
		catch (GeneralSecurityException e) {
			throw new IllegalStateException("Apple 토큰 암호화 처리에 실패했습니다");
		}
	}

}
