package com.glucomate.auth.apple;

import static org.assertj.core.api.Assertions.assertThat;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPublicKey;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;

@DisplayName("Apple 서버 알림 검증")
class AppleNotificationVerifierTest {

	private static final Instant NOW = Instant.parse("2026-12-26T00:00:00Z");

	private static final KeyPair KEY = rsa();

	private final AppleNotificationVerifier verifier = new AppleNotificationVerifier(
			NimbusJwtDecoder.withPublicKey((RSAPublicKey) KEY.getPublic()).build(), "com.example.app",
			Clock.fixed(NOW, ZoneOffset.UTC));

	@Test
	@DisplayName("서명된 알림에서 종류와 사용자를 읽는다 (events는 객체 · 문자열 모두)")
	void reads() {
		var asObject = payload(KEY, "com.example.app", Map.of("type", "consent-revoked", "sub", "apple-user"));
		var asString = payload(KEY, "com.example.app", "{\"type\": \"account-deleted\", \"sub\": \"apple-user\"}");

		assertThat(verifier.verify(asObject)).contains(new AppleNotification("consent-revoked", "apple-user"));
		assertThat(verifier.verify(asString)).contains(new AppleNotification("account-deleted", "apple-user"));
	}

	@Test
	@DisplayName("서명 · 대상이 다르거나 내용이 없으면 거절한다")
	void rejects() {
		var event = Map.of("type", "consent-revoked", "sub", "apple-user");

		assertThat(List.of(payload(rsa(), "com.example.app", event), payload(KEY, "other.app", event),
				payload(KEY, "com.example.app", Map.of("type", "consent-revoked")),
				payload(KEY, "com.example.app", "not-json"), "not-a-jwt"))
			.allSatisfy(payload -> assertThat(verifier.verify(payload)).isEmpty());
	}

	private static String payload(KeyPair key, String audience, Object events) {
		var jwk = new RSAKey.Builder((RSAPublicKey) key.getPublic()).privateKey(key.getPrivate()).build();
		var encoder = new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(jwk)));
		var claims = JwtClaimsSet.builder()
			.claim("iss", "https://appleid.apple.com")
			.audience(List.of(audience))
			.issuedAt(NOW)
			.claim("events", events)
			.build();
		return encoder
			.encode(JwtEncoderParameters.from(JwsHeader.with(SignatureAlgorithm.RS256).build(), claims))
			.getTokenValue();
	}

	private static KeyPair rsa() {
		try {
			var generator = KeyPairGenerator.getInstance("RSA");
			generator.initialize(2048);
			return generator.generateKeyPair();
		}
		catch (java.security.NoSuchAlgorithmException e) {
			throw new IllegalStateException(e);
		}
	}

}
