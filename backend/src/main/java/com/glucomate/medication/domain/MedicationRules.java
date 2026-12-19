package com.glucomate.medication.domain;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** 복약 일정 · 체크 규칙 (docs/phase4-issues.md 38번) */
public class MedicationRules {

	/** 어긴 항목과 코드 (값은 담지 않음) */
	public record Violation(String field, String code) {
	}

	private final MedicationSettings settings;

	public MedicationRules(MedicationSettings settings) {
		this.settings = settings;
	}

	public List<Violation> validate(ScheduleSpec spec) {
		var violations = new ArrayList<Violation>();
		if (spec.slot() == MedicationSlot.CUSTOM && spec.customTime() == null) {
			violations.add(new Violation("customTime", "REQUIRED"));
		}
		if (spec.slot() != MedicationSlot.CUSTOM && spec.customTime() != null) {
			violations.add(new Violation("customTime", "NOT_ALLOWED"));
		}
		int days = spec.daysOfWeek().size();
		switch (spec.repeat()) {
			case DAILY -> {
				if (days > 0) {
					violations.add(new Violation("daysOfWeek", "NOT_ALLOWED"));
				}
			}
			case DAYS_OF_WEEK -> {
				if (days == 0) {
					violations.add(new Violation("daysOfWeek", "REQUIRED"));
				}
			}
			case WEEKLY -> {
				if (days != 1) {
					violations.add(new Violation("daysOfWeek", "ONE_DAY"));
				}
			}
		}
		if (spec.labels().size() > settings.maxLabels()) {
			violations.add(new Violation("labels", "TOO_MANY"));
		}
		else if (spec.labels().stream().map(String::strip).anyMatch(l -> l.isEmpty() || l.length() > settings.labelMaxLength())) {
			violations.add(new Violation("labels", "LENGTH"));
		}
		return violations;
	}

	/** 활성 일정이 active개일 때 하나 더 만들 수 있는지 */
	public boolean canAdd(int active) {
		return active < settings.maxSchedules();
	}

	/** 체크 · 수정은 오늘(사용자 현지)만 */
	public boolean editable(LocalDate date, LocalDate today) {
		return date.equals(today);
	}

}
