package com.glucomate.user.consent;

import org.springframework.web.servlet.HandlerInterceptor;

import com.glucomate.common.security.CurrentUser;
import com.glucomate.common.error.GlucomateException;
import com.glucomate.user.UserErrorCode;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * 로그인한 요청에 필수 동의를 요구한다. 토큰 없는 공개 요청은 보안 설정이 따로 막는다.
 */
class ConsentRequiredInterceptor implements HandlerInterceptor {

	private final ConsentService consentService;

	ConsentRequiredInterceptor(ConsentService consentService) {
		this.consentService = consentService;
	}

	@Override
	public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
		var userId = CurrentUser.id();
		if (userId.isPresent() && !consentService.isRequiredCompleted(userId.get())) {
			throw new GlucomateException(UserErrorCode.CONSENT_REQUIRED);
		}
		return true;
	}

}
