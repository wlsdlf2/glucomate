package com.glucomate.auth.social;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.util.HexFormat;
import java.util.Optional;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import com.glucomate.auth.AuthErrorCode;
import com.glucomate.auth.domain.SocialProvider;
import com.glucomate.common.error.GlucomateException;

import tools.jackson.databind.JsonNode;

/**
 * 실제 소셜 토큰 검증. 다른 앱이 받은 토큰으로 로그인하지 못하게 카카오는 앱 ID를, Google · Apple은 ID 토큰의 대상(aud)을
 * 확인한다. ID 토큰은 nonce가 앱이 보낸 값의 SHA-256인지도 확인해, 토큰만 빼낸 사람이 다시 쓰지 못하게 한다. 토큰 · 소셜 사용자 ID는 로그에 남기지 않는다.
 */
public class ProviderSocialTokenVerifier implements SocialTokenVerifier {

	private static final Logger log = LoggerFactory.getLogger(ProviderSocialTokenVerifier.class);

	private static final Set<String> GOOGLE_ISSUERS = Set.of("https://accounts.google.com", "accounts.google.com");

	private static final Set<String> APPLE_ISSUERS = Set.of("https://appleid.apple.com");

	private final RestClient kakao;

	private final long kakaoAppId;

	private final NimbusJwtDecoder google;

	private final NimbusJwtDecoder apple;

	public ProviderSocialTokenVerifier(RestClient kakao, long kakaoAppId, NimbusJwtDecoder google,
			String googleClientId, NimbusJwtDecoder apple, String appleClientId, Clock clock) {
		this.kakao = kakao;
		this.kakaoAppId = kakaoAppId;
		this.google = google;
		this.apple = apple;
		var timestamps = new JwtTimestampValidator();
		timestamps.setClock(clock);
		google.setJwtValidator(
				new DelegatingOAuth2TokenValidator<>(timestamps, idTokenClaims(GOOGLE_ISSUERS, googleClientId)));
		apple.setJwtValidator(
				new DelegatingOAuth2TokenValidator<>(timestamps, idTokenClaims(APPLE_ISSUERS, appleClientId)));
	}

	@Override
	public Optional<String> verify(SocialProvider provider, String socialToken, String rawNonce) {
		return switch (provider) {
			case KAKAO -> verifyKakao(socialToken);
			case GOOGLE -> verifyIdToken(SocialProvider.GOOGLE, google, socialToken, rawNonce);
			case APPLE -> verifyIdToken(SocialProvider.APPLE, apple, socialToken, rawNonce);
		};
	}

	/** 카카오 액세스 토큰 정보 조회: {id: 회원 번호, app_id} */
	private Optional<String> verifyKakao(String accessToken) {
		try {
			var info = kakao.get()
				.uri("/v1/user/access_token_info")
				.headers(headers -> headers.setBearerAuth(accessToken))
				.retrieve()
				.body(JsonNode.class);
			if (info == null || info.path("app_id").asLong(0) != kakaoAppId || info.path("id").asLong(0) <= 0) {
				return Optional.empty();
			}
			return Optional.of(Long.toString(info.path("id").asLong()));
		}
		catch (HttpClientErrorException.BadRequest | HttpClientErrorException.Unauthorized
				| IllegalArgumentException e) {
			// IllegalArgumentException: 헤더에 넣을 수 없는 글자가 든 토큰. 예외 메시지에 토큰이 있을 수 있어 종류만 남긴다
			log.warn("카카오 토큰 거절 error={}", e.getClass().getSimpleName());
			return Optional.empty();
		}
		catch (RestClientException e) {
			throw unavailable(SocialProvider.KAKAO, e);
		}
	}

	/** 서버가 authorizationCode를 바꿔 Apple에서 직접 받은 ID 토큰. 앱을 거치지 않아 nonce를 보지 않는다 */
	public Optional<String> verifyExchangedAppleToken(String idToken) {
		return decode(SocialProvider.APPLE, apple, idToken).flatMap(ProviderSocialTokenVerifier::subject);
	}

	private Optional<String> verifyIdToken(SocialProvider provider, NimbusJwtDecoder decoder, String idToken,
			String rawNonce) {
		return decode(provider, decoder, idToken).filter(jwt -> {
			var matches = rawNonce != null && !rawNonce.isBlank() && sha256(rawNonce).equals(jwt.getClaimAsString("nonce"));
			if (!matches) {
				log.warn("ID 토큰 거절 provider={} error=nonce", provider);
			}
			return matches;
		}).flatMap(ProviderSocialTokenVerifier::subject);
	}

	private static Optional<String> subject(Jwt jwt) {
		return Optional.ofNullable(jwt.getSubject()).filter(subject -> !subject.isBlank());
	}

	private Optional<Jwt> decode(SocialProvider provider, NimbusJwtDecoder decoder, String idToken) {
		try {
			return Optional.of(decoder.decode(idToken));
		}
		catch (BadJwtException e) {
			log.warn("ID 토큰 거절 provider={} error={}", provider, e.getClass().getSimpleName());
			return Optional.empty();
		}
		catch (JwtException e) {
			// 토큰이 아니라 확인하는 쪽의 실패 (공개 키를 못 받음)
			throw unavailable(provider, e);
		}
	}

	private static String sha256(String value) {
		try {
			var digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
			return HexFormat.of().formatHex(digest);
		}
		catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException(e);
		}
	}

	private static GlucomateException unavailable(SocialProvider provider, Exception cause) {
		log.warn("소셜 로그인 확인 불가 provider={} error={}", provider, cause.getClass().getSimpleName());
		return new GlucomateException(AuthErrorCode.SOCIAL_LOGIN_UNAVAILABLE);
	}

	private static OAuth2TokenValidator<Jwt> idTokenClaims(Set<String> issuers, String clientId) {
		return jwt -> {
			var issuer = jwt.getClaimAsString("iss");
			var valid = jwt.getExpiresAt() != null && issuer != null && issuers.contains(issuer)
					&& jwt.getAudience() != null && jwt.getAudience().contains(clientId);
			return valid ? OAuth2TokenValidatorResult.success()
					: OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token"));
		};
	}

}
