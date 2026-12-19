package com.glucomate.mission.domain;

import java.util.List;
import java.util.regex.Pattern;

/**
 * AI로 다듬은 제목을 쓸지 (docs/phase4-issues.md 36번). 하나라도 어기면 템플릿 문구를 쓴다.
 */
public class PolishedTitleRule {

	/** CLAUDE.md '화면 · 알림 · AI 문구에 쓰지 않는 말' */
	public static final List<String> BANNED = List.of("예측", "치료", "개선 효과", "위험해요", "비정상", "용량", "복용");

	private static final Pattern DIGITS = Pattern.compile("\\d+");

	private final int maxLength;

	public PolishedTitleRule(int maxLength) {
		this.maxLength = maxLength;
	}

	/** 앞뒤 공백 · 따옴표를 걷어 낸다 */
	public String clean(String raw) {
		if (raw == null) {
			return null;
		}
		var text = raw.strip();
		while (text.length() >= 2 && isQuote(text.charAt(0)) && isQuote(text.charAt(text.length() - 1))) {
			text = text.substring(1, text.length() - 1).strip();
		}
		return text;
	}

	public boolean accept(String template, String candidate) {
		if (candidate == null || candidate.isBlank() || candidate.contains("\n") || candidate.length() > maxLength
				|| !candidate.endsWith("?")) {
			return false;
		}
		if (count(candidate, TitleFrame.PLACEHOLDER) != count(template, TitleFrame.PLACEHOLDER)) {
			return false;
		}
		if (BANNED.stream().anyMatch(candidate::contains)) {
			return false;
		}
		return digits(template).equals(digits(candidate));
	}

	private static List<String> digits(String text) {
		return DIGITS.matcher(text).results().map(m -> m.group()).toList();
	}

	private static int count(String text, String part) {
		int count = 0;
		for (int i = text.indexOf(part); i >= 0; i = text.indexOf(part, i + part.length())) {
			count++;
		}
		return count;
	}

	private static boolean isQuote(char c) {
		return c == '"' || c == '\'' || c == '“' || c == '”' || c == '「' || c == '」';
	}

}
