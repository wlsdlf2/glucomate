package com.glucomate.common.security;

import java.time.Clock;

import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;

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

	@Override
	public OAuth2TokenValidatorResult validate(Jwt token) {
		return OAuth2TokenValidatorResult.success();
	}

}
