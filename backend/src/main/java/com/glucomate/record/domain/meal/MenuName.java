package com.glucomate.record.domain.meal;

import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * 즐겨찾기로 묶는 메뉴 이름. 띄어쓰기 · 앞뒤 공백 · 영문 대소문자만 다른 메뉴는 같은 메뉴로 본다 ("제육 덮밥" = "제육덮밥").
 */
public final class MenuName {

	/** 공백 문자 전부 (탭 · 전각 공백 포함) */
	private static final Pattern SPACES = Pattern.compile("[\\s\\p{Z}]+");

	private MenuName() {
	}

	/** 묶음 이름. 메뉴가 비어 있으면 없음 */
	public static Optional<String> keyOf(String menuText) {
		if (menuText == null) {
			return Optional.empty();
		}
		var key = SPACES.matcher(menuText).replaceAll("").toLowerCase(Locale.ROOT);
		return key.isEmpty() ? Optional.empty() : Optional.of(key);
	}

}
