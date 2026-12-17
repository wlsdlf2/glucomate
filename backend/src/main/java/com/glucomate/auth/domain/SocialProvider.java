package com.glucomate.auth.domain;

import java.util.Arrays;
import java.util.Optional;

public enum SocialProvider {

	KAKAO, APPLE, GOOGLE;

	/**
	 * 경로의 소문자 이름(kakao · apple · google)으로 찾는다.
	 */
	public static Optional<SocialProvider> fromPath(String value) {
		return Arrays.stream(values()).filter(provider -> provider.name().toLowerCase().equals(value)).findFirst();
	}

}
