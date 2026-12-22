package com.glucomate.user.consent;

import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import com.glucomate.common.error.CommonErrorCode;
import com.glucomate.common.error.GlucomateException;
import com.glucomate.common.security.CurrentUser;
import com.glucomate.user.UserErrorCode;
import com.glucomate.user.domain.UserRepository;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * 로그인한 요청에 필수 동의를 요구한다. 탈퇴해 없어진 사용자의 토큰이면 401. 토큰 없는 공개 요청은 보안 설정이 따로 막는다.
 */
class ConsentRequiredInterceptor implements HandlerInterceptor {

	private final ConsentService consentService;

	private final UserRepository users;

	ConsentRequiredInterceptor(ConsentService consentService, UserRepository users) {
		this.consentService = consentService;
		this.users = users;
	}

	@Override
	public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
		var userId = CurrentUser.id();
		if (userId.isEmpty() || consentService.isRequiredCompleted(userId.get())) {
			return true;
		}
		// 탈퇴하면 동의 이력도 지워지므로, 동의가 없을 때만 사용자가 있는지 본다
		if (!users.existsById(userId.get())) {
			throw new GlucomateException(CommonErrorCode.UNAUTHORIZED);
		}
		if (!consentNotRequired(handler)) {
			throw new GlucomateException(UserErrorCode.CONSENT_REQUIRED);
		}
		return true;
	}

	private static boolean consentNotRequired(Object handler) {
		return handler instanceof HandlerMethod method && method.hasMethodAnnotation(ConsentNotRequired.class);
	}

}
