package com.glucomate.insight.domain;

/** 끼니 (record의 MealType과 같은 코드) */
public enum MealKind {

	BREAKFAST("아침"), LUNCH("점심"), DINNER("저녁"), SNACK("간식");

	private final String label;

	MealKind(String label) {
		this.label = label;
	}

	public String label() {
		return label;
	}

}
