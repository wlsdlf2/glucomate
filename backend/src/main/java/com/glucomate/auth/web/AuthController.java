package com.glucomate.auth.web;

import java.time.Instant;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.glucomate.auth.application.AuthService;
import com.glucomate.auth.application.TokenPair;
import com.glucomate.auth.domain.SocialProvider;
import com.glucomate.common.error.CommonErrorCode;
import com.glucomate.common.error.GlucomateException;
import com.glucomate.common.ratelimit.RateLimitRule;
import com.glucomate.common.ratelimit.RateLimited;
import com.glucomate.common.security.CurrentUserId;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;

@RestController
class AuthController {

	private final AuthService authService;

	AuthController(AuthService authService) {
		this.authService = authService;
	}

	@PostMapping("/auth/{provider}/login")
	@RateLimited(RateLimitRule.LOGIN)
	LoginResponse login(@PathVariable String provider, @Valid @RequestBody LoginRequest request) {
		var socialProvider = SocialProvider.fromPath(provider)
				.orElseThrow(() -> new GlucomateException(CommonErrorCode.VALIDATION_FAILED));
		var result = authService.login(socialProvider, request.socialToken(), request.nonce(),
				request.authorizationCode());
		return LoginResponse.of(result.tokens(), result.newUser());
	}

	/** Apple 서버 알림. 토큰 대신 본문의 서명으로 확인한다 */
	@PostMapping("/auth/apple/notifications")
	@RateLimited(RateLimitRule.APPLE_NOTIFICATION)
	void appleNotification(@Valid @RequestBody AppleNotificationRequest request) {
		authService.appleNotification(request.payload());
	}

	@PostMapping("/auth/refresh")
	@RateLimited(RateLimitRule.TOKEN_REFRESH)
	TokenResponse refresh(@Valid @RequestBody RefreshRequest request) {
		return TokenResponse.of(authService.refresh(request.refreshToken()));
	}

	@PostMapping("/auth/logout")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void logout(@CurrentUserId Long userId, @Valid @RequestBody RefreshRequest request) {
		authService.logout(userId, request.refreshToken());
	}

	/**
	 * nonce는 ID 토큰을 쓰는 Google · Apple이 보낸다. authorizationCode는 Apple 로그인만 보낸다 (탈퇴 때 폐기할 토큰을 받는 데 씀)
	 */
	record LoginRequest(@NotBlank String socialToken, String nonce, String authorizationCode) {
	}

	record AppleNotificationRequest(@NotBlank String payload) {
	}

	record RefreshRequest(@NotBlank String refreshToken) {
	}

	record TokenResponse(String accessToken, Instant accessTokenExpiresAt, String refreshToken,
			Instant refreshTokenExpiresAt) {

		static TokenResponse of(TokenPair tokens) {
			return new TokenResponse(tokens.accessToken(), tokens.accessTokenExpiresAt(), tokens.refreshToken(),
					tokens.refreshTokenExpiresAt());
		}

	}

	record LoginResponse(String accessToken, Instant accessTokenExpiresAt, String refreshToken,
			Instant refreshTokenExpiresAt, boolean newUser) {

		static LoginResponse of(TokenPair tokens, boolean newUser) {
			return new LoginResponse(tokens.accessToken(), tokens.accessTokenExpiresAt(), tokens.refreshToken(),
					tokens.refreshTokenExpiresAt(), newUser);
		}

	}

}
