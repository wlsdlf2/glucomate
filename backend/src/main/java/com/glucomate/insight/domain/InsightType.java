package com.glucomate.insight.domain;

/** 인사이트 유형 (기능 명세 F-05). 저장 · API 값은 code ("I-01") */
public enum InsightType {

	I01("I-01"), I02("I-02"), I03("I-03"), I04("I-04"), I05("I-05"), I06("I-06"), I07("I-07");

	private final String code;

	InsightType(String code) {
		this.code = code;
	}

	public String code() {
		return code;
	}

	public static InsightType ofCode(String code) {
		for (var type : values()) {
			if (type.code.equals(code)) {
				return type;
			}
		}
		throw new IllegalArgumentException("unknown insight type");
	}

}
