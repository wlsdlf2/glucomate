package com.glucomate.medication.domain;

/**
 * 복약 일정 설정 (`glucomate.medication.*`).
 *
 * @param maxSchedules 활성 일정 최대 개수
 * @param maxLabels 일정 하나의 별칭 최대 개수
 * @param labelMaxLength 별칭 하나의 최대 글자 수
 */
public record MedicationSettings(int maxSchedules, int maxLabels, int labelMaxLength) {

	public MedicationSettings {
		if (maxSchedules < 1 || maxLabels < 1 || labelMaxLength < 1) {
			throw new IllegalArgumentException("medication settings must be at least 1");
		}
	}

}
