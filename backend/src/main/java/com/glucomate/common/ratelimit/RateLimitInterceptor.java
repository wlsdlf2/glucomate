package com.glucomate.common.ratelimit;

import java.time.Clock;
import java.time.Duration;
import java.util.EnumMap;
import java.util.Map;

import org.springframework.http.HttpHeaders;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import com.glucomate.common.error.CommonErrorCode;
import com.glucomate.common.error.GlucomateException;
import com.glucomate.common.security.CurrentUser;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/** {@link RateLimited}가 붙은 요청의 횟수를 센다. IP · 사용자는 메모리에만 두고 로그에 남기지 않는다 */
class RateLimitInterceptor implements HandlerInterceptor {

	private final Map<RateLimitRule, RateLimiter> limiters = new EnumMap<>(RateLimitRule.class);

	private final Clock clock;

	RateLimitInterceptor(RateLimitProperties properties, Clock clock) {
		properties.rules()
			.forEach((rule, limit) -> limiters.put(rule,
					new RateLimiter(limit.limit(), limit.period(), properties.maxKeys())));
		this.clock = clock;
	}

	@Override
	public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
		var limited = handler instanceof HandlerMethod method ? method.getMethodAnnotation(RateLimited.class) : null;
		if (limited == null) {
			return true;
		}
		var key = switch (limited.value().basis()) {
			case ADDRESS -> ClientAddress.group(request.getRemoteAddr());
			case USER -> String.valueOf(CurrentUser.id().orElseThrow());
		};
		var wait = limiters.get(limited.value()).tryAcquire(key, clock.instant());
		if (wait.isPresent()) {
			response.setHeader(HttpHeaders.RETRY_AFTER, String.valueOf(seconds(wait.get())));
			throw new GlucomateException(CommonErrorCode.RATE_LIMITED);
		}
		return true;
	}

	/** 초로 올림 (알려 준 만큼 기다렸는데 또 거절되지 않게) */
	private static long seconds(Duration wait) {
		return wait.plusSeconds(1).minusNanos(1).toSeconds();
	}

}
