package com.glucomate.common.security;

import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.web.servlet.HandlerExceptionResolver;

import com.glucomate.common.error.CommonErrorCode;
import com.glucomate.common.error.GlucomateException;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * 인증 실패를 다른 에러와 같은 {code, message, traceId} 형식으로 돌려준다.
 * 응답은 전역 예외 처리(GlobalExceptionHandler)에 맡겨 형식을 한곳에서 만든다.
 */
class ErrorResponseAuthenticationEntryPoint implements AuthenticationEntryPoint {

	private final HandlerExceptionResolver resolver;

	ErrorResponseAuthenticationEntryPoint(HandlerExceptionResolver resolver) {
		this.resolver = resolver;
	}

	@Override
	public void commence(HttpServletRequest request, HttpServletResponse response,
			AuthenticationException authException) {
		var code = AccessTokenValidator.isExpired(authException)
				? CommonErrorCode.AUTH_TOKEN_EXPIRED
				: CommonErrorCode.UNAUTHORIZED;
		resolver.resolveException(request, response, null, new GlucomateException(code));
	}

}
