package com.glucomate.common.security;

import org.springframework.core.MethodParameter;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

import com.glucomate.common.error.CommonErrorCode;
import com.glucomate.common.error.GlucomateException;

class CurrentUserIdArgumentResolver implements HandlerMethodArgumentResolver {

	@Override
	public boolean supportsParameter(MethodParameter parameter) {
		return parameter.hasParameterAnnotation(CurrentUserId.class)
				&& Long.class.equals(parameter.getParameterType());
	}

	@Override
	public Object resolveArgument(MethodParameter parameter, ModelAndViewContainer mavContainer,
			NativeWebRequest webRequest, WebDataBinderFactory binderFactory) {
		// 보호된 경로에서만 쓰므로 비어 있으면 보안 설정이 잘못된 것
		return CurrentUser.id().orElseThrow(() -> new GlucomateException(CommonErrorCode.UNAUTHORIZED));
	}

}
