package com.glucomate.reward.config;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/** glucomate.reward.* (설정값 표 5절 + docs/decisions.md 2026-12-19) */
@Validated
@ConfigurationProperties("glucomate.reward")
public record RewardProperties(@Min(1) int fastingRecorded, @Min(1) int mealRecorded, @Min(1) int pairCompleted,
		@Min(1) int medicationChecked, @Min(1) int exerciseRecorded, @Min(1) int missionDay, @Min(1) int missionResult,
		@Min(1) int weeklyGoal, @Min(1) int weeklyGoalDays, @Min(1) int welcome, @Min(1) int dailyCap,
		@Min(1) int backfillCutoffHours, @Min(1) int clockSkewLimitDays, @Min(1) int recentLimit,
		@Min(1) int ledgerPageSize, @Min(1) int ledgerMaxPageSize, @NotBlank String reconcileCron) {
}
