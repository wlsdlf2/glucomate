package com.glucomate.user.profile;

import java.time.ZoneId;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 프로필 기본값과 허용 범위. 키는 설정값 표를 따르고, 범위는 혈당 입력 범위 · 페어링 식후 창과 같은 키를 읽는다.
 */
@Configuration(proxyBeanMethods = false)
class ProfileConfig {

	@Bean
	ProfilePolicy profilePolicy(@Value("${glucomate.glucose.min-mg-dl}") int glucoseMin,
			@Value("${glucomate.glucose.max-mg-dl}") int glucoseMax,
			@Value("${glucomate.pairing.after-min-minutes}") int alarmMin,
			@Value("${glucomate.pairing.after-max-minutes}") int alarmMax) {
		return new ProfilePolicy(new ProfileLimits(glucoseMin, glucoseMax, alarmMin, alarmMax));
	}

	@Bean
	ProfileSettings defaultProfileSettings(ProfilePolicy policy,
			@Value("${glucomate.profile.default-timezone}") String timezone,
			@Value("${glucomate.target.fasting-default-min}") int fastingMin,
			@Value("${glucomate.target.fasting-default-max}") int fastingMax,
			@Value("${glucomate.target.post-meal-default-max}") int postMealMax,
			@Value("${glucomate.alarm.post-meal-minutes}") int alarmMinutes) {
		var fasting = new TargetRange(fastingMin, fastingMax);
		var postMeal = new TargetRange(null, postMealMax);
		// 수정 API로 저장할 수 없는 값이 새 사용자의 기본값이 되지 않게, 같은 규칙으로 시작할 때 확인한다
		var violations = policy.violations(new ProfileChange(timezone, fasting, postMeal, alarmMinutes, null));
		if (!violations.isEmpty()) {
			throw new IllegalStateException("프로필 기본값이 허용 범위 밖입니다: " + violations);
		}
		return new ProfileSettings(ZoneId.of(timezone), fasting, postMeal, alarmMinutes, Theme.SKY);
	}

}
