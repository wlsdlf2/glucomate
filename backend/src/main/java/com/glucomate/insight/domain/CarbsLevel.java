package com.glucomate.insight.domain;

/** 탄수 정도 · I-01 구간 (record의 CarbsLevel과 같은 코드) */
public enum CarbsLevel {

	LOW("적게", "탄수화물이 적은"), MEDIUM("보통", "탄수화물이 보통인"), HIGH("많이", "탄수화물이 많은");

	private final String label;

	private final String phrase;

	CarbsLevel(String label, String phrase) {
		this.label = label;
		this.phrase = phrase;
	}

	public String label() {
		return label;
	}

	/** 문구 안에서: "탄수화물이 많은 식사" */
	public String phrase() {
		return phrase;
	}

}
