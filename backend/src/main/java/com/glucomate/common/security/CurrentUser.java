package com.glucomate.common.security;

import java.util.Optional;

import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

/**
 * 지금 요청의 Access 토큰에 담긴 사용자 ID. 토큰 없이 들어온 공개 경로에서는 빈 값.
 */
public final class CurrentUser {

	private CurrentUser() {
	}

	public static Optional<Long> id() {
		if (SecurityContextHolder.getContext().getAuthentication() instanceof JwtAuthenticationToken token) {
			return Optional.of(Long.valueOf(token.getName()));
		}
		return Optional.empty();
	}

}
