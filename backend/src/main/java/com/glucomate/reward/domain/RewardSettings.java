package com.glucomate.reward.domain;

import java.time.Duration;

/**
 * 지급 표 · 지급 규칙의 값 (설정값 표 5절). 값은 glucomate.reward.* 설정 키에서 온다.
 *
 * @param backfillCutoff 행동 시각이 기기 입력 시각보다 이만큼 넘게 이르면 보상 없음 (몰아 적기)
 * @param clockSkewLimit 기기 입력 시각이 서버 수신 시각보다 이만큼 넘게 이르면 보상 없음 (기기 시계 조작)
 * @param weeklyGoalDays 한 주에 기록한 날이 이만큼 이상이면 주간 목표 달성
 */
public record RewardSettings(int fastingRecorded, int mealRecorded, int pairCompleted, int medicationChecked,
		int exerciseRecorded, int missionDay, int missionResult, int weeklyGoal, int welcome, int dailyCap,
		Duration backfillCutoff, Duration clockSkewLimit, int weeklyGoalDays) {

	public RewardSettings {
		positive(fastingRecorded, "fasting-recorded");
		positive(mealRecorded, "meal-recorded");
		positive(pairCompleted, "pair-completed");
		positive(medicationChecked, "medication-checked");
		positive(exerciseRecorded, "exercise-recorded");
		positive(missionDay, "mission-day");
		positive(missionResult, "mission-result");
		positive(weeklyGoal, "weekly-goal");
		positive(welcome, "welcome");
		positive(dailyCap, "daily-cap");
		positive(weeklyGoalDays, "weekly-goal-days");
		if (backfillCutoff == null || !backfillCutoff.isPositive()) {
			throw invalid("backfill-cutoff-hours");
		}
		if (clockSkewLimit == null || !clockSkewLimit.isPositive()) {
			throw invalid("clock-skew-limit-days");
		}
	}

	public int baseAmount(RewardReason reason) {
		return switch (reason) {
			case FASTING_RECORDED -> fastingRecorded;
			case MEAL_RECORDED -> mealRecorded;
			case PAIR_COMPLETED -> pairCompleted;
			case MEDICATION_CHECKED -> medicationChecked;
			case EXERCISE_RECORDED -> exerciseRecorded;
			case MISSION_DAY -> missionDay;
			case MISSION_RESULT -> missionResult;
			case WEEKLY_GOAL -> weeklyGoal;
			case WELCOME -> welcome;
		};
	}

	private static void positive(int value, String key) {
		if (value < 1) {
			throw invalid(key);
		}
	}

	private static IllegalArgumentException invalid(String key) {
		return new IllegalArgumentException("glucomate.reward." + key + " 값이 맞지 않습니다");
	}

}
