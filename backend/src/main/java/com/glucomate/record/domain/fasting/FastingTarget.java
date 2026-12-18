package com.glucomate.record.domain.fasting;

/**
 * 공복 목표 범위 (mg/dL, 최소 · 최대 포함).
 */
public record FastingTarget(int min, int max) {

	boolean contains(int valueMgDl) {
		return valueMgDl >= min && valueMgDl <= max;
	}

}
