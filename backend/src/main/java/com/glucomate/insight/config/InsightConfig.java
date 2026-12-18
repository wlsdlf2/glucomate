package com.glucomate.insight.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.glucomate.insight.domain.InsightEngine;
import com.glucomate.insight.domain.InsightSettings;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(InsightProperties.class)
class InsightConfig {

	/** 순수 도메인에 넘기는 기준값. 값이 맞지 않으면(시간대 4개 · 0시 시작 등) 앱이 뜨지 않는다 */
	@Bean
	InsightSettings insightSettings(InsightProperties properties) {
		var min = properties.minSamples();
		if (properties.carbBucket().lowMaxG() >= properties.carbBucket().mediumMaxG()) {
			throw new IllegalStateException("glucomate.insight.carb-bucket: low-max-g < medium-max-g 이어야 합니다");
		}
		return new InsightSettings(properties.windowDays(), min.carbBucket(), min.mealType(), min.exerciseGroup(),
				min.menu(), min.outOfRange(), min.fastingPeriod(), min.dinnerFasting(),
				properties.carbBucket().lowMaxG(), properties.carbBucket().mediumMaxG(),
				properties.outOfRange().slotStartHours(), properties.dinnerFasting().cutoffHour());
	}

	@Bean
	InsightEngine insightEngine(InsightSettings settings) {
		return new InsightEngine(settings);
	}

}
