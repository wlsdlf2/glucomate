package com.glucomate.mission.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/** glucomate.mission.* (설정값 표 3절 + docs/decisions.md 2026-12-19) */
@Validated
@ConfigurationProperties("glucomate.mission")
public record MissionProperties(@Min(1) int maxConcurrent, @Min(1) int maxSuggestionsPerDay, @Min(1) int defaultDays,
		@Min(1) int defaultTargetCount, @Min(1) int lowFrequencyTargetCount, @Min(1) int baselineWindowDays,
		@Valid @NotNull Result result, @Valid @NotNull Walk walk, @Min(0) @Max(23) int earlyDinnerCutoffHour,
		@NotBlank String closeCron) {

	public record Result(@Min(1) int minSamples, @Min(1) int minDiffMgDl) {
	}

	public record Walk(@Min(1) int afterMealMinutes, @Min(1) int suggestedMinutes) {
	}

}
