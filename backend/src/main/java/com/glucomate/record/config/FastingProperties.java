package com.glucomate.record.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

import com.glucomate.record.domain.fasting.FastingPolicy;

/**
 * glucomate.fasting.* 설정 키. min-hours-since-meal은 설정값 표(docs/notion/15) 그대로, query-max-days는 가정값
 * (docs/decisions.md).
 */
@ConfigurationProperties("glucomate.fasting")
public record FastingProperties(int minHoursSinceMeal, int queryMaxDays) {

	public FastingProperties {
		if (minHoursSinceMeal < 1 || queryMaxDays < 1) {
			throw new IllegalStateException("공복 설정값은 1 이상이어야 합니다: min-hours-since-meal="
					+ minHoursSinceMeal + ", query-max-days=" + queryMaxDays);
		}
	}

	public FastingPolicy toPolicy() {
		return new FastingPolicy(Duration.ofHours(minHoursSinceMeal));
	}

}
