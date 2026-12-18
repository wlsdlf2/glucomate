package com.glucomate.insight.domain;

/** 측정 구분 (record의 GlucoseContext와 같은 코드) */
public enum ReadingContext {

	FASTING, BEFORE_MEAL, AFTER_MEAL, BEDTIME, EXERCISE, OTHER;

	/** I-05에서 공복 목표로 보는 측정 (공복 · 식전), 나머지는 식후 목표 (docs/decisions.md) */
	boolean usesFastingTarget() {
		return this == FASTING || this == BEFORE_MEAL;
	}

}
