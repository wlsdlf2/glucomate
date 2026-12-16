package com.glucomate.support;

import java.time.Clock;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/**
 * 통합 테스트에서 운영용 Clock(systemUTC) 대신 TestClock을 주입한다.
 * 테스트마다 초기화는 {@link TestClockResetListener}가 맡는다.
 */
@TestConfiguration(proxyBeanMethods = false)
public class TestClockConfiguration {

	@Bean
	@Primary
	TestClock testClock() {
		return TestClock.atDefault();
	}

}
