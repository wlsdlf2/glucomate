package com.glucomate.auth.apple;

import java.time.Clock;
import java.util.Map;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/** Apple 서버 알림의 서명 · 발급자 · 대상을 확인하고 읽는다 */
public class AppleNotificationVerifier {

	private static final Logger log = LoggerFactory.getLogger(AppleNotificationVerifier.class);

	private static final String ISSUER = "https://appleid.apple.com";

	private static final JsonMapper JSON = new JsonMapper();

	private final NimbusJwtDecoder decoder;

	public AppleNotificationVerifier(NimbusJwtDecoder decoder, String clientId, Clock clock) {
		this.decoder = decoder;
		var timestamps = new JwtTimestampValidator();
		timestamps.setClock(clock);
		OAuth2TokenValidator<Jwt> claims = jwt -> ISSUER.equals(jwt.getClaimAsString("iss"))
				&& jwt.getAudience() != null && jwt.getAudience().contains(clientId)
						? OAuth2TokenValidatorResult.success()
						: OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token"));
		decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(timestamps, claims));
	}

	public Optional<AppleNotification> verify(String payload) {
		try {
			// 문서는 객체로 적혀 있고, 문자열로 오는 경우도 읽는다
			Object events = decoder.decode(payload).getClaim("events");
			var map = events instanceof String text ? JSON.readValue(text, Map.class) : events;
			if (map instanceof Map<?, ?> event && event.get("type") instanceof String type
					&& event.get("sub") instanceof String subject) {
				return Optional.of(new AppleNotification(type, subject));
			}
			return Optional.empty();
		}
		catch (JwtException | JacksonException e) {
			log.warn("Apple 알림 거절 error={}", e.getClass().getSimpleName());
			return Optional.empty();
		}
	}

}
