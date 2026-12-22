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
		@NotNull Medication medication) {

	public record Medication(@Min(0) int beforeMealOffsetMinutes, @Min(0) int afterMealOffsetMinutes) {
	}

}
