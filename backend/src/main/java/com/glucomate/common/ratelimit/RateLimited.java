package com.glucomate.common.ratelimit;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** 횟수를 제한할 요청. 로그인한 요청은 사용자별, 아니면 IP별로 센다. 넘으면 429 RATE_LIMITED와 Retry-After */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface RateLimited {

	RateLimitRule value();

}
