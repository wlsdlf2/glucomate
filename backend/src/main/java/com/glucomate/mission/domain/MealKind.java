package com.glucomate.mission.domain;

/** 끼니 (record의 BREAKFAST · LUNCH · DINNER · SNACK과 같은 이름) */
public enum MealKind {

	BREAKFAST("아침"), LUNCH("점심"), DINNER("저녁"), SNACK("간식");

	private final String label;

	MealKind(String label) {
		this.label = label;
	}

	public String label() {
		return label;
	}

	/** 아침 · 점심 · 저녁 (끼니 구분이 없는 실험의 대상) */
	public boolean main() {
		return this != SNACK;
	}

}
