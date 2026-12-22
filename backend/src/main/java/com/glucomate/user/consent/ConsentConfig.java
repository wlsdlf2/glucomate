package com.glucomate.user.consent;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.handler.MappedInterceptor;

import com.glucomate.common.error.ErrorCodes;
import com.glucomate.user.UserErrorCode;
import com.glucomate.user.domain.UserRepository;

/**
 * 인터셉터를 WebMvcConfigurer 대신 MappedInterceptor 빈으로 등록한다.
 * WebMvcConfigurer는 다른 모듈의 웹 슬라이스 테스트(@WebMvcTest)에도 들어가 ConsentService가 없다고 실패하기 때문.
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(ConsentProperties.class)
class ConsentConfig {

	/** 동의를 보지 않는 경로: 로그인 · 갱신 · 로그아웃. 그 밖에 동의 전에도 쓰는 요청은 {@link ConsentNotRequired} */
	private static final String[] CONSENT_NOT_REQUIRED = { "/auth/**", "/error" };

	@Bean
	MappedInterceptor consentRequiredInterceptor(ConsentService consentService, UserRepository users) {
		return new MappedInterceptor(new String[] { "/**" }, CONSENT_NOT_REQUIRED,
				new ConsentRequiredInterceptor(consentService, users));
	}

	@Bean
	ConsentRules consentRules(ConsentProperties properties) {
		return new ConsentRules(properties.requiredVersions());
	}

	@Bean
	ErrorCodes userErrorCodes() {
		return ErrorCodes.of(UserErrorCode.values());
	}

}
