package com.glucomate.mission.domain;

/**
 * AI에 보내는 제목 틀. 대상 이름(끼니 · 메뉴 · 시간대)은 {@value #PLACEHOLDER}로 비워 외부로 보내지 않고, 다듬은 뒤 채운다.
 *
 * @param value 비운 대상 이름, 비운 것이 없으면 null
 */
public record TitleFrame(String text, String value) {

	public static final String PLACEHOLDER = "{대상}";

	public String fill(String polished) {
		return value == null ? polished : polished.replace(PLACEHOLDER, value);
	}

}
