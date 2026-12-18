package com.glucomate.insight.domain;

/** 아직 없는 유형이 열리기까지 남은 기록 수. 메뉴(I-04)는 가장 많이 먹은 메뉴와 횟수 (없으면 null · 0) */
public record InsightProgress(InsightType type, int remaining, String menuName, int menuCount) {

	static InsightProgress of(InsightType type, int remaining) {
		return new InsightProgress(type, remaining, null, 0);
	}

}
