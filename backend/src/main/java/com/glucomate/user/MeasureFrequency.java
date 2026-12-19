package com.glucomate.user;

/** 평소 측정 빈도 (기능 명세 F-07 '측정 빈도 맞춤') */
public enum MeasureFrequency {

	LESS_THAN_DAILY(false), DAILY_1_2(false), DAILY_3_PLUS(true), CGM(true);

	private final boolean everyMeal;

	MeasureFrequency(boolean everyMeal) {
		this.everyMeal = everyMeal;
	}

	/** 측정 빈도 맞춤 표에서 고른 끼니 하나가 아니라 기록한 모든 끼니가 대상인지 ('하루 3회 이상' · 'CGM') */
	public boolean everyMeal() {
		return everyMeal;
	}

}
