package com.glucomate.user.profile;

import java.time.Instant;
import java.time.LocalTime;
import java.util.List;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.time.ZoneId;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * 사용자 프로필. 사용자와 1:1이고 사용자를 만들 때 기본값으로 함께 만든다.
 */
@Entity
@Table(name = "user_profiles")
public class UserProfile {

	@Id
	private Long userId;

	@Column(nullable = false)
	private String timezone;

	@Column(nullable = false)
	private Integer fastingTargetMin;

	@Column(nullable = false)
	private Integer fastingTargetMax;

	private Integer postMealTargetMin;

	@Column(nullable = false)
	private Integer postMealTargetMax;

	@Column(nullable = false)
	private Integer postMealAlarmMinutes;

	/** LESS_THAN_DAILY / DAILY_1_2 / DAILY_3_PLUS / CGM. 입력 화면은 남은 온보딩에서 */
	@Column(nullable = false)
	private String measureFrequency = "DAILY_1_2";

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private Theme theme = Theme.SKY;

	@Column(nullable = false)
	private LocalTime wakeTime = LocalTime.of(7, 0);

	@Column(nullable = false)
	private LocalTime fastingTime = LocalTime.of(7, 30);

	/** null = 안 먹음 */
	private LocalTime breakfastTime = LocalTime.of(8, 0);

	/** null = 안 먹음 */
	private LocalTime lunchTime = LocalTime.of(12, 30);

	/** null = 안 먹음 */
	private LocalTime dinnerTime = LocalTime.of(19, 0);

	@Column(nullable = false)
	private LocalTime bedTime = LocalTime.of(23, 0);

	@JdbcTypeCode(SqlTypes.ARRAY)
	@Column(nullable = false)
	private String[] alarmMeals = { "DINNER" };

	private String diabetesType;

	private String primaryMeasure;

	private Boolean usesMedication;

	private Instant onboardingCompletedAt;

	@Column(nullable = false)
	private Instant createdAt;

	@Column(nullable = false)
	private Instant updatedAt;

	protected UserProfile() {
	}

	public static UserProfile create(long userId, ProfileSettings settings, Instant now) {
		var profile = new UserProfile();
		profile.userId = userId;
		profile.createdAt = now;
		profile.apply(settings, now);
		return profile;
	}

	public void apply(ProfileSettings settings, Instant now) {
		timezone = settings.timezone().getId();
		fastingTargetMin = settings.fastingTarget().min();
		fastingTargetMax = settings.fastingTarget().max();
		postMealTargetMin = settings.postMealTarget().min();
		postMealTargetMax = settings.postMealTarget().max();
		postMealAlarmMinutes = settings.postMealAlarmMinutes();
		theme = settings.theme();
		updatedAt = now;
	}

	public String measureFrequency() {
		return measureFrequency;
	}

	public RoutineSettings routine() {
		return new RoutineSettings(wakeTime, fastingTime, breakfastTime, lunchTime, dinnerTime, bedTime,
				List.of(alarmMeals), measureFrequency, diabetesType, primaryMeasure, usesMedication);
	}

	public void applyRoutine(RoutineSettings routine, Instant now) {
		wakeTime = routine.wake();
		fastingTime = routine.fasting();
		breakfastTime = routine.breakfast();
		lunchTime = routine.lunch();
		dinnerTime = routine.dinner();
		bedTime = routine.bed();
		alarmMeals = routine.alarmMeals().toArray(String[]::new);
		measureFrequency = routine.measureFrequency();
		diabetesType = routine.diabetesType();
		primaryMeasure = routine.primaryMeasure();
		usesMedication = routine.usesMedication();
		updatedAt = now;
	}

	public boolean onboardingCompleted() {
		return onboardingCompletedAt != null;
	}

	/** @return 처음 마쳤으면 true (다시 보내면 그대로) */
	public boolean completeOnboarding(Instant now) {
		if (onboardingCompletedAt != null) {
			return false;
		}
		onboardingCompletedAt = now;
		updatedAt = now;
		return true;
	}

	public ProfileSettings settings() {
		return new ProfileSettings(ZoneId.of(timezone), new TargetRange(fastingTargetMin, fastingTargetMax),
				new TargetRange(postMealTargetMin, postMealTargetMax), postMealAlarmMinutes, theme);
	}

}
