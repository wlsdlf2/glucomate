package com.glucomate.mission.domain;

/**
 * 실험 템플릿 (기능 명세 F-06). 판정 규칙이 코드라 표로 두지 않는다 (docs/decisions.md).
 */
public enum MissionTemplate {

	/** 대상 끼니 탄수화물 한 단계 줄이기 */
	M01("M-01", true, false, Comparison.RISE),
	/** 식후 15분 걷기 */
	M02("M-02", false, false, Comparison.RISE),
	/** 자주 먹는 메뉴 대신 다른 메뉴 */
	M03("M-03", true, false, Comparison.RISE),
	/** 식후 2시간 혈당 기록 */
	M04("M-04", false, true, Comparison.HABIT),
	/** 범위 밖 시간대에 재기 */
	M05("M-05", false, true, Comparison.HABIT),
	/** 일어나서 공복 혈당 재기 */
	M06("M-06", false, true, Comparison.HABIT),
	/** 저녁 일찍 끝내기 · 저녁 탄수 줄이기 → 다음 날 공복 */
	M07("M-07", true, true, Comparison.FASTING);

	private final String code;

	private final boolean linksMeal;

	private final boolean measuring;

	private final Comparison comparison;

	MissionTemplate(String code, boolean linksMeal, boolean measuring, Comparison comparison) {
		this.code = code;
		this.linksMeal = linksMeal;
		this.measuring = measuring;
		this.comparison = comparison;
	}

	/** 저장 · API 값 ("M-01") */
	public String code() {
		return code;
	}

	/** 사용자가 식사를 실험에 넣어야 하는지 (식사 적기의 '실험에 넣기') */
	public boolean linksMeal() {
		return linksMeal;
	}

	/** 측정이 필요한 실험인지 (목표 횟수가 측정 빈도를 넘지 않게) */
	public boolean measuring() {
		return measuring;
	}

	public Comparison comparison() {
		return comparison;
	}

	public static MissionTemplate ofCode(String code) {
		for (var template : values()) {
			if (template.code.equals(code)) {
				return template;
			}
		}
		throw new IllegalArgumentException("unknown mission template");
	}

	/** 결과를 무엇과 비교하는지 */
	public enum Comparison {

		/** 식사 상승폭: 시작 전 30일 대상 식사 vs 수행한 식사 */
		RISE,
		/** 공복: 시작 전 30일 공복 vs 수행한 저녁 다음 날 공복 */
		FASTING,
		/** 비교 없음 (기록 습관) */
		HABIT

	}

}
