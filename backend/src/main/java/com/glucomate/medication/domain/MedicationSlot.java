package com.glucomate.medication.domain;

/** 복약 시점 (기능 명세 F-09). 순서는 하루 흐름 */
public enum MedicationSlot {

	WAKE_UP("기상 직후"), BEFORE_BREAKFAST("아침 식전"), AFTER_BREAKFAST("아침 식후"), AFTER_LUNCH("점심 식후"),
	BEFORE_DINNER("저녁 식전"), AFTER_DINNER("저녁 식후"), BEDTIME("취침 전"), CUSTOM("직접 시각");

	private final String label;

	MedicationSlot(String label) {
		this.label = label;
	}

	public String label() {
		return label;
	}

}
