package com.glucomate.record.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.glucomate.record.domain.fasting.DailyFastingPicker;
import com.glucomate.record.domain.fasting.FastingQueryPolicy;
import com.glucomate.record.domain.fasting.FastingSuggestion;

/**
 * 순수 도메인 규칙인 공복 판정 클래스에 설정값을 넣어 빈으로 등록한다.
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(FastingProperties.class)
class FastingConfig {

	@Bean
	DailyFastingPicker dailyFastingPicker() {
		return new DailyFastingPicker();
	}

	@Bean
	FastingSuggestion fastingSuggestion(FastingProperties properties) {
		return new FastingSuggestion(properties.toPolicy());
	}

	@Bean
	FastingQueryPolicy fastingQueryPolicy(FastingProperties properties) {
		return new FastingQueryPolicy(properties.queryMaxDays());
	}

}
