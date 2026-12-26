package com.glucomate.auth.social;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.params.provider.Arguments.arguments;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.MessageDigest;
import java.security.interfaces.RSAPublicKey;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HexFormat;
import java.util.List;
import java.util.stream.Stream;

import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import com.glucomate.auth.AuthErrorCode;
import com.glucomate.auth.domain.SocialProvider;
import com.glucomate.common.error.GlucomateException;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;

@ExtendWith(OutputCaptureExtension.class)
@DisplayName("소셜 토큰 검증")
class ProviderSocialTokenVerifierTest {

	private static final long APP_ID = 1234;

	private static final String CLIENT_ID = "server.apps.googleusercontent.com";

	private static final String BUNDLE_ID = "com.example.app";

	private static final String APPLE_ISSUER = "https://appleid.apple.com";

	private static final Instant NOW = Instant.parse("2026-12-24T00:00:00Z");

	private static final String TOKEN_INFO = "https://kapi.test/v1/user/access_token_info";

	private static final String RAW_NONCE = "raw-nonce";

	/** SHA-256("raw-nonce"). 앱이 제공자에 넘기고 ID 토큰에 담기는 값 */
	private static final String NONCE_CLAIM = sha256(RAW_NONCE);

	private static final KeyPair KEY = rsa();

	private final RestClient.Builder builder = RestClient.builder().baseUrl("https://kapi.test");

	private final MockRestServiceServer kakao = MockRestServiceServer.bindTo(builder).build();

	private final ProviderSocialTokenVerifier verifier = new ProviderSocialTokenVerifier(builder.build(), APP_ID,
			NimbusJwtDecoder.withPublicKey((RSAPublicKey) KEY.getPublic()).build(), CLIENT_ID,
			NimbusJwtDecoder.withPublicKey((RSAPublicKey) KEY.getPublic()).build(), BUNDLE_ID,
			Clock.fixed(NOW, ZoneOffset.UTC));

	@Test
	@DisplayName("카카오: 우리 앱으로 발급된 토큰이면 회원 번호를 돌려준다")
	void kakaoOk() {
		kakao.expect(requestTo(TOKEN_INFO))
			.andExpect(header("Authorization", "Bearer kakao-token"))
			.andRespond(withSuccess("{\"id\": 999, \"app_id\": 1234, \"expires_in\": 100}", MediaType.APPLICATION_JSON));

		assertThat(verifier.verify(SocialProvider.KAKAO, "kakao-token", null)).contains("999");
		kakao.verify();
	}

	@ParameterizedTest
	@DisplayName("카카오: 다른 앱의 토큰이거나 응답에 회원 번호 · 앱 ID가 없으면 거절한다")
	@ValueSource(strings = { "{\"id\": 999, \"app_id\": 1}", "{\"id\": 999}", "{\"app_id\": 1234}", "{}" })
	void kakaoRejectsBody(String body) {
		kakao.expect(requestTo(TOKEN_INFO)).andRespond(withSuccess(body, MediaType.APPLICATION_JSON));

		assertThat(verifier.verify(SocialProvider.KAKAO, "kakao-token", null)).isEmpty();
	}

	@ParameterizedTest
	@DisplayName("카카오: 토큰이 잘못됐다고 하면(400 · 401) 거절하고, 로그에 토큰을 남기지 않는다")
	@ValueSource(ints = { 401, 400 })
	void kakaoRejectsToken(int status, CapturedOutput output) {
		kakao.expect(requestTo(TOKEN_INFO)).andRespond(withStatus(HttpStatus.valueOf(status)));

		assertThat(verifier.verify(SocialProvider.KAKAO, "secret-kakao-token", null)).isEmpty();
		assertThat(output).doesNotContain("secret-kakao-token");
	}

	@ParameterizedTest
	@DisplayName("카카오: 카카오 쪽 문제(429 · 5xx)면 로그인 실패가 아니라 '잠시 뒤 다시'로 알린다")
	@ValueSource(ints = { 429, 500, 503 })
	void kakaoUnavailable(int status) {
		kakao.expect(requestTo(TOKEN_INFO)).andRespond(withStatus(HttpStatus.valueOf(status)));

		assertUnavailable(() -> verifier.verify(SocialProvider.KAKAO, "kakao-token", null));
	}

	@Test
	@DisplayName("Google · Apple: 공개 키를 받지 못하면 '잠시 뒤 다시'로 알린다")
	void publicKeysUnavailable() {
		var unreachable = new ProviderSocialTokenVerifier(builder.build(), APP_ID,
				NimbusJwtDecoder.withJwkSetUri("http://127.0.0.1:9/certs").build(), CLIENT_ID,
				NimbusJwtDecoder.withJwkSetUri("http://127.0.0.1:9/keys").build(), BUNDLE_ID,
				Clock.fixed(NOW, ZoneOffset.UTC));
		var token = idToken(KEY, "https://accounts.google.com", CLIENT_ID, NOW.plusSeconds(600));

		assertUnavailable(() -> unreachable.verify(SocialProvider.GOOGLE, token, RAW_NONCE));
		assertUnavailable(() -> unreachable.verify(SocialProvider.APPLE,
				idToken(KEY, APPLE_ISSUER, BUNDLE_ID, NOW.plusSeconds(600)), RAW_NONCE));
	}

	@Test
	@DisplayName("Google: 발급자(iss)가 없는 토큰은 거절한다")
	void googleWithoutIssuer() {
		assertThat(verifier.verify(SocialProvider.GOOGLE, idToken(KEY, null, CLIENT_ID, NOW.plusSeconds(600)), RAW_NONCE))
			.isEmpty();
	}

	private static void assertUnavailable(ThrowingCallable call) {
		assertThatThrownBy(call).isInstanceOfSatisfying(GlucomateException.class,
				e -> assertThat(e.errorCode()).isEqualTo(AuthErrorCode.SOCIAL_LOGIN_UNAVAILABLE));
	}

	@ParameterizedTest
	@DisplayName("Google: 우리 클라이언트 ID로 발급된 유효한 ID 토큰이면 sub를 돌려준다")
	@ValueSource(strings = { "https://accounts.google.com", "accounts.google.com" })
	void googleOk(String issuer) {
		var token = idToken(KEY, issuer, CLIENT_ID, NOW.plusSeconds(600));

		assertThat(verifier.verify(SocialProvider.GOOGLE, token, RAW_NONCE)).contains("social-user");
	}

	@Test
	@DisplayName("Google: 대상 · 발급자가 다르거나, 만료됐거나, 서명이 다르거나, JWT가 아니면 거절한다")
	void googleRejects() {
		var issuer = "https://accounts.google.com";
		var later = NOW.plusSeconds(600);

		assertThat(List.of(idToken(KEY, issuer, "other-client", later), idToken(KEY, "https://evil.test", CLIENT_ID, later),
				idToken(KEY, issuer, CLIENT_ID, NOW.minusSeconds(120)), idToken(rsa(), issuer, CLIENT_ID, later),
				"not-a-jwt"))
			.allSatisfy(token -> assertThat(verifier.verify(SocialProvider.GOOGLE, token, RAW_NONCE)).isEmpty());
	}

	@Test
	@DisplayName("Apple: 우리 Bundle ID로 발급된 유효한 ID 토큰이면 sub를 돌려준다")
	void appleOk() {
		var token = idToken(KEY, APPLE_ISSUER, BUNDLE_ID, NOW.plusSeconds(600));

		assertThat(verifier.verify(SocialProvider.APPLE, token, RAW_NONCE)).contains("social-user");
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("badAppleTokens")
	@DisplayName("Apple: 대상 · 발급자가 다르거나, 만료됐거나, 서명이 다르거나, JWT가 아니면 거절한다")
	void appleRejects(String reason, String token) {
		assertThat(verifier.verify(SocialProvider.APPLE, token, RAW_NONCE)).isEmpty();
	}

	private static Stream<Arguments> badAppleTokens() {
		var later = NOW.plusSeconds(600);
		return Stream.of(arguments("다른 앱", idToken(KEY, APPLE_ISSUER, "other.app", later)),
				arguments("다른 발급자", idToken(KEY, "https://accounts.google.com", BUNDLE_ID, later)),
				arguments("발급자 없음", idToken(KEY, null, BUNDLE_ID, later)),
				arguments("만료", idToken(KEY, APPLE_ISSUER, BUNDLE_ID, NOW.minusSeconds(120))),
				arguments("다른 서명", idToken(rsa(), APPLE_ISSUER, BUNDLE_ID, later)),
				arguments("JWT 아님", "not-a-jwt"));
	}

	@Test
	@DisplayName("다른 제공자의 유효한 토큰은 거절한다")
	void rejectsOtherProvidersToken() {
		var later = NOW.plusSeconds(600);

		assertThat(verifier.verify(SocialProvider.APPLE,
				idToken(KEY, "https://accounts.google.com", CLIENT_ID, later), RAW_NONCE)).isEmpty();
		assertThat(verifier.verify(SocialProvider.GOOGLE, idToken(KEY, APPLE_ISSUER, BUNDLE_ID, later), RAW_NONCE)).isEmpty();
	}

	@ParameterizedTest
	@DisplayName("Google · Apple: ID 토큰의 nonce가 보낸 값의 SHA-256이 아니면 거절한다")
	@EnumSource(value = SocialProvider.class, names = { "GOOGLE", "APPLE" })
	void rejectsNonce(SocialProvider provider) {
		var issuer = provider == SocialProvider.APPLE ? APPLE_ISSUER : "https://accounts.google.com";
		var audience = provider == SocialProvider.APPLE ? BUNDLE_ID : CLIENT_ID;
		var later = NOW.plusSeconds(600);
		var token = idToken(KEY, issuer, audience, later);

		assertThat(verifier.verify(provider, token, "other-nonce")).isEmpty();
		assertThat(verifier.verify(provider, token, null)).isEmpty();
		assertThat(verifier.verify(provider, token, NONCE_CLAIM)).isEmpty();
		assertThat(verifier.verify(provider, idToken(KEY, issuer, audience, later, null), RAW_NONCE)).isEmpty();
	}

	@Test
	@DisplayName("Apple 코드 교환으로 받은 ID 토큰은 nonce 없이 확인하되, 대상이 다르면 거절한다")
	void appleExchangedToken() {
		var later = NOW.plusSeconds(600);

		assertThat(verifier.verifyExchangedAppleToken(idToken(KEY, APPLE_ISSUER, BUNDLE_ID, later, null)))
			.contains("social-user");
		assertThat(verifier.verifyExchangedAppleToken(idToken(KEY, APPLE_ISSUER, "other.app", later, null))).isEmpty();
	}

	private static String sha256(String value) {
		try {
			return HexFormat.of()
				.formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
		}
		catch (java.security.NoSuchAlgorithmException e) {
			throw new IllegalStateException(e);
		}
	}

	private static String idToken(KeyPair key, String issuer, String audience, Instant expiresAt) {
		return idToken(key, issuer, audience, expiresAt, NONCE_CLAIM);
	}

	private static String idToken(KeyPair key, String issuer, String audience, Instant expiresAt, String nonce) {
		var jwk = new RSAKey.Builder((RSAPublicKey) key.getPublic()).privateKey(key.getPrivate()).build();
		var encoder = new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(jwk)));
		var claims = JwtClaimsSet.builder()
			.claims(all -> {
				if (issuer != null) {
					all.put("iss", issuer);
				}
				if (nonce != null) {
					all.put("nonce", nonce);
				}
			})
			.audience(List.of(audience))
			.subject("social-user")
			.issuedAt(expiresAt.minusSeconds(3600))
			.expiresAt(expiresAt)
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
