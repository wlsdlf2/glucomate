package com.glucomate.mission.domain;

/** 사용자 시각의 시간 범위, 시작 포함 · 끝 제외 (0 ≤ from < to ≤ 24) */
public record HourRange(int from, int to) {

	public HourRange {
		if (from < 0 || to > 24 || from >= to) {
			throw new IllegalArgumentException("시간 범위가 맞지 않습니다");
		}
	}

	public boolean contains(int hour) {
		return hour >= from && hour < to;
	}

}
