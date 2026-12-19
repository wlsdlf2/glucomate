package com.glucomate.notification.push;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.security.KeyPairGenerator;
import java.security.Signature;
import java.time.Instant;
import java.util.Base64;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import tools.jackson.databind.json.JsonMapper;

class ServiceAccountTokenTest {

	@Test
	@DisplayName("서비스 계정 키로 RS256 JWT를 만든다 (iss · scope · aud · 1시간)")
	void jwt() throws Exception {
		var pair = KeyPairGenerator.getInstance("RSA").generateKeyPair();
		var pem = "-----BEGIN PRIVATE KEY-----\n"
				+ Base64.getMimeEncoder().encodeToString(pair.getPrivate().getEncoded()) + "\n-----END PRIVATE KEY-----\n";
		var account = new ServiceAccountToken.Account("push@demo.iam.gserviceaccount.com", pem,
				"https://oauth2.googleapis.com/token");

		var jwt = ServiceAccountToken.assertion(account, Instant.parse("2026-12-16T03:00:00Z"));

		var parts = jwt.split("\\.");
		var claims = JsonMapper.builder().build()
			.readTree(new String(Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8));
		assertThat(claims.get("iss").asString()).isEqualTo("push@demo.iam.gserviceaccount.com");
		assertThat(claims.get("scope").asString()).isEqualTo("https://www.googleapis.com/auth/firebase.messaging");
		assertThat(claims.get("aud").asString()).isEqualTo("https://oauth2.googleapis.com/token");
		assertThat(claims.get("exp").asLong() - claims.get("iat").asLong()).isEqualTo(3600);
		var verifier = Signature.getInstance("SHA256withRSA");
		verifier.initVerify(pair.getPublic());
		verifier.update((parts[0] + "." + parts[1]).getBytes(StandardCharsets.US_ASCII));
		assertThat(verifier.verify(Base64.getUrlDecoder().decode(parts[2]))).isTrue();
	}

}
