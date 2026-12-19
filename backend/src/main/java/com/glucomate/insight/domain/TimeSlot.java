package com.glucomate.insight.domain;

/** I-05 시간대. 시작 시각은 설정(insight.out-of-range.slot-start-hours)의 같은 순서 값 */
public enum TimeSlot {

	DAWN("새벽"), MORNING("오전"), AFTERNOON("오후"), EVENING("저녁");

	private final String label;

	TimeSlot(String label) {
		this.label = label;
	}

	public String label() {
		return label;
	}

}
