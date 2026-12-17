package com.glucomate.common.security;

import java.time.Clock;

import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2ErrorCodes;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtValidationException;

/**
 * Access 토큰의 만료를 주입받은 Clock으로 확인한다. 만료 시각 정각부터 만료로 본다 (허용 오차 없음).
 */
public class AccessTokenValidator implements OAuth2TokenValidator<Jwt> {

	/** 만료된 토큰을 401 AUTH_TOKEN_EXPIRED로 구분하는 데 쓰는 오류 코드 */
	public static final String EXPIRED_ERROR_CODE = "access_token_expired";

	private final Clock clock;

	public AccessTokenValidator(Clock clock) {
		this.clock = clock;
	}

	private static final OAuth2Error EXPIRED = new OAuth2Error(EXPIRED_ERROR_CODE, "Access 토큰이 만료됨", null);

	private static final OAuth2Error NO_EXPIRY = new OAuth2Error(OAuth2ErrorCodes.INVALID_TOKEN, "만료 시각이 없는 토큰", null);

	@Override
	public OAuth2TokenValidatorResult validate(Jwt token) {
		var expiresAt = token.getExpiresAt();
		if (expiresAt == null) {
			return OAuth2TokenValidatorResult.failure(NO_EXPIRY);
		}
		if (!clock.instant().isBefore(expiresAt)) {
			return OAuth2TokenValidatorResult.failure(EXPIRED);
		}
		return OAuth2TokenValidatorResult.success();
	}

	/**
	 * 인증 실패 원인 중에 만료 판정이 있는지 본다.
	 */
	static boolean isExpired(Throwable failure) {
		for (Throwable t = failure; t != null; t = t.getCause()) {
			if (t instanceof JwtValidationException validation && validation.getErrors().stream()
					.anyMatch(error -> EXPIRED_ERROR_CODE.equals(error.getErrorCode()))) {
				return true;
			}
		}
		return false;
	}

}
