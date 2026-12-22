package com.glucomate.common.ratelimit;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** 횟수를 제한할 요청. 사용자별로 셀지 IP별로 셀지는 {@link RateLimitRule}이 정한다. 넘으면 429 RATE_LIMITED와 Retry-After */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface RateLimited {

	RateLimitRule value();

}
