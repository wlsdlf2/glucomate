package com.glucomate.common.ratelimit;

import java.time.Clock;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.handler.MappedInterceptor;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(RateLimitProperties.class)
class RateLimitConfig {

	/**
	 * DB를 보는 동의 확인보다 먼저 돌아야 한다. MappedInterceptor 빈은 @Order가 아니라 등록 순서로 돌고, common이 user보다 먼저
	 * 등록된다. 순서가 바뀌면 RateLimitIntegrationTest가 실패한다
	 */
	@Bean
	MappedInterceptor rateLimitInterceptor(RateLimitProperties properties, Clock clock) {
		return new MappedInterceptor(null, new RateLimitInterceptor(properties, clock));
	}

}
