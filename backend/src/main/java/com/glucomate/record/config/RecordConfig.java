package com.glucomate.record.config;

import java.time.Duration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.glucomate.common.error.ErrorCodes;
import com.glucomate.record.RecordErrorCode;
import com.glucomate.record.domain.exercise.ExerciseLimits;
import com.glucomate.record.domain.exercise.ExerciseRecordPolicy;
import com.glucomate.record.domain.glucose.GlucoseRecordPolicy;
import com.glucomate.record.domain.glucose.RecordLimits;
import com.glucomate.record.domain.glucose.SafetyNoticePolicy;
import com.glucomate.record.domain.meal.MealLimits;
import com.glucomate.record.domain.meal.MealRecordPolicy;
import com.glucomate.record.domain.meal.PostMealAlarmPolicy;

/**
 * 기록 입력 규칙 · 안내 코드 규칙에 설정값(설정값 표 1 · 6절)을 넣어 빈으로 등록한다.
 */
@Configuration(proxyBeanMethods = false)
class RecordConfig {

	@Bean
	ErrorCodes recordErrorCodes() {
		return ErrorCodes.of(RecordErrorCode.values());
	}

	@Bean
	GlucoseRecordPolicy glucoseRecordPolicy(@Value("${glucomate.glucose.min-mg-dl}") int glucoseMin,
			@Value("${glucomate.glucose.max-mg-dl}") int glucoseMax,
			@Value("${glucomate.record.memo-max-length}") int memoMaxLength,
			@Value("${glucomate.record.future-tolerance}") Duration futureTolerance) {
		return new GlucoseRecordPolicy(new RecordLimits(glucoseMin, glucoseMax, memoMaxLength, futureTolerance));
	}

	@Bean
	MealRecordPolicy mealRecordPolicy(@Value("${glucomate.meal.menu-max-length}") int menuMaxLength,
			@Value("${glucomate.meal.carbs-max-g}") int carbsMaxG,
			@Value("${glucomate.record.future-tolerance}") Duration futureTolerance) {
		return new MealRecordPolicy(new MealLimits(menuMaxLength, carbsMaxG, futureTolerance));
	}

	@Bean
	ExerciseRecordPolicy exerciseRecordPolicy(@Value("${glucomate.exercise.duration-min-minutes}") int durationMin,
			@Value("${glucomate.exercise.duration-max-minutes}") int durationMax,
			@Value("${glucomate.record.future-tolerance}") Duration futureTolerance) {
		return new ExerciseRecordPolicy(new ExerciseLimits(durationMin, durationMax, futureTolerance));
	}

	@Bean
	PostMealAlarmPolicy postMealAlarmPolicy() {
		return new PostMealAlarmPolicy();
	}

	@Bean
	SafetyNoticePolicy safetyNoticePolicy(@Value("${glucomate.safety.low-threshold}") int low,
			@Value("${glucomate.safety.high-threshold}") int high) {
		return new SafetyNoticePolicy(low, high);
	}

}
