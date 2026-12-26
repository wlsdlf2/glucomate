package com.glucomate.auth.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * glucomate.auth.* (설정값 표 7절). 서명 키(jwt-secret)는 common.security.JwtConfig가 읽는다.
 */
@ConfigurationProperties(prefix = "glucomate.auth")
public record AuthProperties(Duration accessTokenTtl, Duration refreshTokenTtl, Social social) {

	/** 소셜 토큰 검증. 앱 ID · 클라이언트 ID는 앱에도 담기는 공개 식별자 */
	public record Social(String kakaoBaseUrl, long kakaoAppId, String googleClientId, String googleJwkSetUri,
			String appleClientId, String appleJwkSetUri, Duration connectTimeout, Duration readTimeout) {
	}

}
