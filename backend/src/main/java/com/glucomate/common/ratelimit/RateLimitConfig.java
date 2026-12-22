package com.glucomate.common.ratelimit;

import java.time.Clock;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.web.servlet.handler.MappedInterceptor;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(RateLimitProperties.class)
class RateLimitConfig {

	/** DB를 보는 동의 확인보다 먼저 */
	@Bean
	@Order(Ordered.HIGHEST_PRECEDENCE)
	MappedInterceptor rateLimitInterceptor(RateLimitProperties properties, Clock clock) {
		return new MappedInterceptor(null, new RateLimitInterceptor(properties, clock));
	}

}
