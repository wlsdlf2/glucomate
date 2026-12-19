package com.glucomate.notification.config;

import java.time.LocalTime;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** `glucomate.alarm.*` (설정값 표 4절, send-window-minutes는 새 가정값) */
@Validated
@ConfigurationProperties("glucomate.alarm")
public record AlarmProperties(@Min(1) int mealCheckDelayMinutes, @Min(1) int sendWindowMinutes,
		@NotNull LocalTime quietStart, @NotNull LocalTime quietEnd, @Min(1) int dailyCap,
		@NotNull Medication medication, @NotNull Reengage reengage) {

	/** 기록 공백 단계 시작 일 (`reengage.stage-days`: 1~2 / 3~7 / 8~28 / 29+) */
	public record Reengage(@Min(1) int dailyFrom, @Min(1) int weeklyFrom, @Min(1) int pauseFrom) {
	}

	public record Medication(@Min(0) int beforeMealOffsetMinutes, @Min(0) int afterMealOffsetMinutes) {
	}

}
