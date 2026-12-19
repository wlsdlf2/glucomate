package com.glucomate.medication.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.Min;

/** `glucomate.medication.*` (docs/phase4-issues.md 38번, 설정값 표에 없던 가정값) */
@Validated
@ConfigurationProperties("glucomate.medication")
public record MedicationProperties(@Min(1) int maxSchedules, @Min(1) int maxLabels, @Min(1) int labelMaxLength) {
}
