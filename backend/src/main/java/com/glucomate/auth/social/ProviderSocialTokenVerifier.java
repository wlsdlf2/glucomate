package com.glucomate.auth.social;

import java.time.Clock;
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
 * 확인한다. 토큰 · 소셜 사용자 ID는 로그에 남기지 않는다.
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
	public Optional<String> verify(SocialProvider provider, String socialToken) {
		return switch (provider) {
			case KAKAO -> verifyKakao(socialToken);
			case GOOGLE -> verifyIdToken(SocialProvider.GOOGLE, google, socialToken);
			case APPLE -> verifyIdToken(SocialProvider.APPLE, apple, socialToken);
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

	private Optional<String> verifyIdToken(SocialProvider provider, NimbusJwtDecoder decoder, String idToken) {
		try {
			return Optional.ofNullable(decoder.decode(idToken).getSubject()).filter(subject -> !subject.isBlank());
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
