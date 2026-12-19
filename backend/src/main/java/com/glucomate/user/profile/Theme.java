package com.glucomate.user.profile;

import java.util.Arrays;
import java.util.Optional;

/**
 * 화면 테마 (기능 명세 F-10). 모두 무료이고 별사탕과 무관하다.
 */
public enum Theme {

	SKY, PEACH, LAVENDER, MINT, LEMON;

	/** 이름이 정확히 같을 때만 (대소문자 구분) */
	static Optional<Theme> parse(String value) {
		return Arrays.stream(values()).filter(theme -> theme.name().equals(value)).findFirst();
	}

}
