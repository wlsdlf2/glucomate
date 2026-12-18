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
import com.glucomate.record.domain.query.PageLimits;
import com.glucomate.record.domain.query.RecordQueryPolicy;

/**
 * 기록 입력 규칙 · 안내 코드 규칙에 설정값(설정값 표 1 · 6절)을 넣어 빈으로 등록한다.
 */
@Configuration(proxyBeanMethods = false)
class RecordConfig {

	// DB가 받는 범위 (V5 · V6의 CHECK · varchar 길이). 마이그레이션을 바꾸면 이 값도 함께 바꾼다
	static final int DB_GLUCOSE_MIN = 20;

	static final int DB_GLUCOSE_MAX = 600;

	static final int DB_MEMO_MAX_LENGTH = 200;

	static final int DB_MENU_MAX_LENGTH = 100;

	static final int DB_CARBS_MAX_G = 500;

	static final int DB_DURATION_MIN = 1;

	static final int DB_DURATION_MAX = 600;

	@Bean
	ErrorCodes recordErrorCodes() {
		return ErrorCodes.of(RecordErrorCode.values());
	}

	@Bean
	GlucoseRecordPolicy glucoseRecordPolicy(@Value("${glucomate.glucose.min-mg-dl}") int glucoseMin,
			@Value("${glucomate.glucose.max-mg-dl}") int glucoseMax,
			@Value("${glucomate.record.memo-max-length}") int memoMaxLength,
			@Value("${glucomate.record.future-tolerance}") Duration futureTolerance) {
		requireWithin("glucomate.glucose.min-mg-dl", glucoseMin, DB_GLUCOSE_MIN, DB_GLUCOSE_MAX);
		requireWithin("glucomate.glucose.max-mg-dl", glucoseMax, DB_GLUCOSE_MIN, DB_GLUCOSE_MAX);
		requireWithin("glucomate.record.memo-max-length", memoMaxLength, 1, DB_MEMO_MAX_LENGTH);
		return new GlucoseRecordPolicy(new RecordLimits(glucoseMin, glucoseMax, memoMaxLength, futureTolerance));
	}

	@Bean
	MealRecordPolicy mealRecordPolicy(@Value("${glucomate.meal.menu-max-length}") int menuMaxLength,
			@Value("${glucomate.meal.carbs-max-g}") int carbsMaxG,
			@Value("${glucomate.record.future-tolerance}") Duration futureTolerance) {
		requireWithin("glucomate.meal.menu-max-length", menuMaxLength, 1, DB_MENU_MAX_LENGTH);
		requireWithin("glucomate.meal.carbs-max-g", carbsMaxG, 0, DB_CARBS_MAX_G);
		return new MealRecordPolicy(new MealLimits(menuMaxLength, carbsMaxG, futureTolerance));
	}

	@Bean
	ExerciseRecordPolicy exerciseRecordPolicy(@Value("${glucomate.exercise.duration-min-minutes}") int durationMin,
			@Value("${glucomate.exercise.duration-max-minutes}") int durationMax,
			@Value("${glucomate.record.future-tolerance}") Duration futureTolerance) {
		requireWithin("glucomate.exercise.duration-min-minutes", durationMin, DB_DURATION_MIN, DB_DURATION_MAX);
		requireWithin("glucomate.exercise.duration-max-minutes", durationMax, DB_DURATION_MIN, DB_DURATION_MAX);
		return new ExerciseRecordPolicy(new ExerciseLimits(durationMin, durationMax, futureTolerance));
	}

	@Bean
	RecordQueryPolicy recordQueryPolicy(@Value("${glucomate.record.page-default-size}") int defaultSize,
			@Value("${glucomate.record.page-max-size}") int maxSize) {
		if (maxSize < 1 || defaultSize < 1 || defaultSize > maxSize) {
			throw new IllegalStateException("기록 목록 페이지 크기 설정이 잘못됐습니다: 기본 " + defaultSize + ", 최대 " + maxSize);
		}
		return new RecordQueryPolicy(new PageLimits(defaultSize, maxSize));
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

	/**
	 * 설정값이 DB 허용 범위보다 넓으면 입력 검증은 통과하고 저장에서 500이 나므로, 시작할 때 막는다.
	 */
	private static void requireWithin(String key, int value, int min, int max) {
		if (value < min || value > max) {
			throw new IllegalStateException(
					"설정값이 DB 허용 범위(" + min + "~" + max + ", V5 · V6 마이그레이션) 밖입니다: " + key + "=" + value);
		}
	}

}
