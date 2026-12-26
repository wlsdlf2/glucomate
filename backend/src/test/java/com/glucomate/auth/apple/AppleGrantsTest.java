package com.glucomate.auth.apple;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.ECPublicKey;
import java.security.spec.ECGenParameterSpec;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.converter.FormHttpMessageConverter;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import com.nimbusds.jose.crypto.ECDSAVerifier;
import com.nimbusds.jwt.SignedJWT;

@ExtendWith(OutputCaptureExtension.class)
@DisplayName("Apple 토큰 교환과 폐기")
class AppleGrantsTest {

	private static final Instant NOW = Instant.parse("2026-12-26T00:00:00Z");

	private static final KeyPair KEY = ec();

	private final RestClient.Builder builder = RestClient.builder()
		.baseUrl("https://apple.test")
		.configureMessageConverters(converters -> converters.addCustomConverter(new FormHttpMessageConverter()));

	private final MockRestServiceServer apple = MockRestServiceServer.bindTo(builder).build();

	private final TokenCipher cipher = new TokenCipher(TokenCipherTest.key((byte) 1));

	private final AppleClientSecret secret = new AppleClientSecret("TEAM123456", "KEY1234567", "com.example.app",
			pem(), Clock.fixed(NOW, ZoneOffset.UTC));

	private final AppleGrants grants = new AppleGrants(builder.build(), "com.example.app", secret, cipher,
			idToken -> "id-token".equals(idToken) ? Optional.of("apple-user") : Optional.empty());

	@Test
	@DisplayName("클라이언트 비밀은 Team ID · 키 ID · Bundle ID를 담아 ES256으로 서명하고, 곧 만료된다")
	void clientSecret() throws Exception {
		var jwt = SignedJWT.parse(secret.create());

		assertThat(jwt.verify(new ECDSAVerifier((ECPublicKey) KEY.getPublic()))).isTrue();
		assertThat(jwt.getHeader().getKeyID()).isEqualTo("KEY1234567");
		assertThat(jwt.getJWTClaimsSet().getIssuer()).isEqualTo("TEAM123456");
		assertThat(jwt.getJWTClaimsSet().getSubject()).isEqualTo("com.example.app");
		assertThat(jwt.getJWTClaimsSet().getAudience()).containsExactly("https://appleid.apple.com");
		assertThat(jwt.getJWTClaimsSet().getExpirationTime().toInstant()).isEqualTo(NOW.plusSeconds(300));
	}

	@Test
	@DisplayName("코드를 refresh token으로 바꿔 암호화해서 돌려준다")
	void exchange() {
		apple.expect(requestTo("https://apple.test/auth/token"))
			.andExpect(content().formDataContains(Map.of("grant_type", "authorization_code", "code", "the-code",
					"client_id", "com.example.app")))
			.andRespond(withSuccess("{\"refresh_token\": \"refresh-1\", \"id_token\": \"id-token\"}",
					MediaType.APPLICATION_JSON));

		var encrypted = grants.exchange("the-code", "apple-user");

		assertThat(encrypted).map(cipher::decrypt).contains("refresh-1");
		apple.verify();
	}

	@Test
	@DisplayName("다른 사람의 코드면 저장하지 않는다")
	void exchangeOtherUser() {
		apple.expect(requestTo("https://apple.test/auth/token"))
			.andRespond(withSuccess("{\"refresh_token\": \"refresh-1\", \"id_token\": \"id-token\"}",
					MediaType.APPLICATION_JSON));

		assertThat(grants.exchange("the-code", "someone-else")).isEmpty();
	}

	@Test
	@DisplayName("교환이 실패해도 예외를 던지지 않고, 로그에 코드를 남기지 않는다")
	void exchangeFails(CapturedOutput output) {
		apple.expect(requestTo("https://apple.test/auth/token")).andRespond(withStatus(HttpStatus.BAD_REQUEST));

		assertThat(grants.exchange("secret-code", "apple-user")).isEmpty();
		assertThat(output).doesNotContain("secret-code");
	}

	@Test
	@DisplayName("저장한 값을 풀어 Apple에 폐기를 요청한다")
	void revoke() {
		apple.expect(requestTo("https://apple.test/auth/revoke"))
			.andExpect(content().formDataContains(
					Map.of("token", "refresh-1", "token_type_hint", "refresh_token", "client_id", "com.example.app")))
			.andRespond(withSuccess());

		grants.revoke(cipher.encrypt("refresh-1"));

		apple.verify();
	}

	@Test
	@DisplayName("폐기가 실패해도 예외를 던지지 않고, 로그에 토큰을 남기지 않는다")
	void revokeFails(CapturedOutput output) {
		apple.expect(requestTo("https://apple.test/auth/revoke")).andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));

		grants.revoke(cipher.encrypt("secret-refresh"));

		assertThat(output).doesNotContain("secret-refresh").contains("Apple 토큰 폐기 실패");
	}

	@Test
	@DisplayName("저장한 값이 깨져 있어도 예외를 던지지 않는다")
	void revokeCorrupted(CapturedOutput output) {
		grants.revoke("AAAA");

		assertThat(output).contains("Apple 토큰 폐기 실패");
	}

	@Test
	@DisplayName("키 설정이 없으면 Apple을 부르지 않는다")
	void disabled() {
		var off = AppleGrants.disabled();

		assertThat(off.exchange("the-code", "apple-user")).isEmpty();
		off.revoke("anything");
		apple.verify();
	}

	private static String pem() {
		return "-----BEGIN PRIVATE KEY-----\\n" + Base64.getEncoder().encodeToString(KEY.getPrivate().getEncoded())
				+ "\\n-----END PRIVATE KEY-----";
	}

	private static KeyPair ec() {
		try {
			var generator = KeyPairGenerator.getInstance("EC");
			generator.initialize(new ECGenParameterSpec("secp256r1"));
			return generator.generateKeyPair();
		}
		catch (java.security.GeneralSecurityException e) {
			throw new IllegalStateException(e);
		}
	}

}
