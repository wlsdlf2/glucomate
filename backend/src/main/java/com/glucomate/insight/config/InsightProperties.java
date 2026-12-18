package com.glucomate.insight.config;

import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** glucomate.insight.* (설정값 표 2절 + docs/decisions.md 2026-12-19) */
@Validated
@ConfigurationProperties("glucomate.insight")
public record InsightProperties(@Min(1) int windowDays, @Valid @NotNull MinSamples minSamples,
		@Valid @NotNull CarbBucket carbBucket, @Valid @NotNull OutOfRange outOfRange,
		@Valid @NotNull DinnerFasting dinnerFasting, @Valid @NotNull FastingTrend fastingTrend, @Min(0) int recomputeDebounceSeconds,
		@Min(1) int recomputePollSeconds, @Min(1) int recomputeBatchSize, @Min(1) int recomputeFailureMaxDelayMinutes,
		@NotBlank String fullRecomputeCron, @Min(0) int newBadgeDays) {

	public record MinSamples(@Min(1) int carbBucket, @Min(1) int mealType, @Min(1) int exerciseGroup,
			@Min(1) int menu, @Min(1) int outOfRange, @Min(1) int fastingPeriod, @Min(1) int dinnerFasting) {
	}

	public record CarbBucket(@Min(1) int lowMaxG, @Min(1) int mediumMaxG) {
	}

	public record OutOfRange(@NotNull @Size(min = 4, max = 4) List<@Min(0) @Max(23) Integer> slotStartHours) {
	}

	public record DinnerFasting(@Min(0) @Max(23) int cutoffHour) {
	}

	public record FastingTrend(@Min(1) int periodDays) {
	}

}
