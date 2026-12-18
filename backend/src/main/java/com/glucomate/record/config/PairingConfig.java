package com.glucomate.record.config;

import java.time.Duration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.glucomate.record.domain.pairing.ExerciseAfterMeal;
import com.glucomate.record.domain.pairing.MealGlucosePairing;
import com.glucomate.record.domain.pairing.OtherMealBetween;
import com.glucomate.record.domain.pairing.PairingScope;

/**
 * 페어링 관련 순수 도메인 규칙(MealGlucosePairing · 식후 운동 · 사이 식사 · 다시 계산할 범위)에 설정값을 넣어 빈으로 등록한다.
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(PairingProperties.class)
class PairingConfig {

	@Bean
	MealGlucosePairing mealGlucosePairing(PairingProperties properties) {
		return new MealGlucosePairing(properties.toPolicy());
	}

	/** 설정값 표 1절 exercise.after-meal-window-minutes */
	@Bean
	ExerciseAfterMeal exerciseAfterMeal(@Value("${glucomate.exercise.after-meal-window-minutes}") int windowMinutes) {
		return new ExerciseAfterMeal(Duration.ofMinutes(windowMinutes));
	}

	@Bean
	OtherMealBetween otherMealBetween() {
		return new OtherMealBetween();
	}

	@Bean
	PairingScope pairingScope(PairingProperties properties, ExerciseAfterMeal exerciseAfterMeal) {
		return new PairingScope(properties.toPolicy(), exerciseAfterMeal.window());
	}

}
