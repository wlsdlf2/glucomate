package com.glucomate.common.ratelimit;

import java.time.Duration;
import java.util.Arrays;
import java.util.Map;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param maxKeys 묶음마다 기억할 사용자 · IP 수
 * @param rules 묶음별 한도
 */
@ConfigurationProperties("glucomate.rate-limit")
record RateLimitProperties(int maxKeys, Map<RateLimitRule, Limit> rules) {

	RateLimitProperties {
		if (rules == null || !rules.keySet().containsAll(Arrays.asList(RateLimitRule.values()))) {
			throw new IllegalArgumentException("요청 횟수 한도(glucomate.rate-limit.rules)가 빠져 있어요.");
		}
	}

	/** period 동안 limit번 */
	record Limit(int limit, Duration period) {
	}

}
