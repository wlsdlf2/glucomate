package com.glucomate.notification.config;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.Set;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

/** `glucomate.alarm.*` (설정값 표 4절, send-window-minutes는 새 가정값) */
@Validated
@ConfigurationProperties("glucomate.alarm")
public record AlarmProperties(@Min(1) int mealCheckDelayMinutes, @Min(1) int sendWindowMinutes,
		@NotNull LocalTime quietStart, @NotNull LocalTime quietEnd, @Min(1) int dailyCap,
		@NotNull Medication medication, @NotNull Reengage reengage, @Min(0) int missionBeforeMealMinutes,
		@NotEmpty Set<DayOfWeek> fewMeasureDays, @Min(1) int ignoreStreak, @Min(0) int ignoreAfterHours,
		@NotNull Reduced reduced, @NotNull DefaultMealTimes defaultMealTimes) {

	/** 안 먹는 끼니 대신 쓰는 끼니 시각 */
	public record DefaultMealTimes(@NotNull LocalTime breakfast, @NotNull LocalTime lunch, @NotNull LocalTime dinner) {
	}

	/** 줄어든 알림은 며칠에 한 번 */
	public record Reduced(@Min(2) int halfEveryDays, @Min(3) int weeklyEveryDays) {
	}

	/** 기록 공백 단계 시작 일 (`reengage.stage-days`: 1~2 / 3~7 / 8~28 / 29+) */
	public record Reengage(@Min(1) int dailyFrom, @Min(1) int weeklyFrom, @Min(1) int pauseFrom,
			@Min(1) int weeklyEveryDays) {
	}

	public record Medication(@Min(0) int beforeMealOffsetMinutes, @Min(0) int afterMealOffsetMinutes) {
	}

}
