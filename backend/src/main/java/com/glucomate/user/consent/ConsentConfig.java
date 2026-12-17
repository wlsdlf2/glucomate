package com.glucomate.user.consent;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.handler.MappedInterceptor;

import com.glucomate.common.error.ErrorCodes;
import com.glucomate.user.UserErrorCode;

/**
 * 인터셉터를 WebMvcConfigurer 대신 MappedInterceptor 빈으로 등록한다.
 * WebMvcConfigurer는 다른 모듈의 웹 슬라이스 테스트(@WebMvcTest)에도 들어가 ConsentService가 없다고 실패하기 때문.
 */
@Configuration(proxyBeanMethods = false)
class ConsentConfig {

	/** 동의 전에도 써야 하는 경로: 동의 화면, 로그인 · 갱신 · 로그아웃 */
	private static final String[] CONSENT_NOT_REQUIRED = { "/users/me/consents", "/auth/**", "/error" };

	@Bean
	MappedInterceptor consentRequiredInterceptor(ConsentService consentService) {
		return new MappedInterceptor(new String[] { "/**" }, CONSENT_NOT_REQUIRED,
				new ConsentRequiredInterceptor(consentService));
	}

	@Bean
	ErrorCodes userErrorCodes() {
		return ErrorCodes.of(UserErrorCode.values());
	}

}
