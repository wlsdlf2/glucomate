package com.glucomate.auth.token;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import javax.crypto.SecretKey;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

import com.glucomate.common.security.JwtSecretKey;
import com.nimbusds.jose.jwk.source.ImmutableSecret;

@DisplayName("Access 토큰 발급")
class AccessTokenIssuerTest {

	static final Instant NOW = Instant.parse("2026-12-16T00:00:00Z");

	static final long USER_ID = 42L;

	final SecretKey key = JwtSecretKey.from("test-only-jwt-secret-0123456789abcdef");

	final AccessTokenIssuer issuer = new AccessTokenIssuer(new NimbusJwtEncoder(new ImmutableSecret<>(key)),
			Clock.fixed(NOW, ZoneOffset.UTC), Duration.ofMinutes(30));

	@Test
	@DisplayName("토큰의 subject는 사용자 ID다")
	void subjectIsUserId() {
		var jwt = decode(issuer.issue(USER_ID));

		assertThat(jwt.getSubject()).isEqualTo(String.valueOf(USER_ID));
	}

	@Test
	@DisplayName("만료 시각은 발급 30분 뒤다")
	void expiresThirtyMinutesAfterIssue() {
		var issued = issuer.issue(USER_ID);
		var jwt = decode(issued);

		assertThat(jwt.getIssuedAt()).isEqualTo(NOW);
		assertThat(jwt.getExpiresAt()).isEqualTo(NOW.plus(Duration.ofMinutes(30)));
		assertThat(issued.expiresAt()).isEqualTo(jwt.getExpiresAt());
	}

	private Jwt decode(AccessToken issued) {
		var decoder = NimbusJwtDecoder.withSecretKey(key).build();
		// 시각 검증은 AuthenticationTest가 맡는다. 여기서는 담긴 값만 본다
		decoder.setJwtValidator(jwt -> OAuth2TokenValidatorResult.success());
		return decoder.decode(issued.value());
	}

}
