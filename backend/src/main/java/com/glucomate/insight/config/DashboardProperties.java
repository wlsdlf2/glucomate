package com.glucomate.insight.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

/** glucomate.dashboard.* (docs/decisions.md 2026-12-23) */
@Validated
@ConfigurationProperties("glucomate.dashboard")
public record DashboardProperties(@Min(1) @Max(92) int weekDays, @Min(1) @Max(92) int monthDays,
		@Min(1) int minDaysForChange) {
}
