package com.glucomate.notification.domain;

import java.util.regex.Pattern;

/** 푸시 토큰 형식 (FCM · APNs 토큰은 영문 · 숫자 · : _ - . 로 이루어짐) */
public final class DeviceTokenRule {

	/** 토큰 최대 길이 (DB 열 길이와 같음) */
	public static final int MAX_LENGTH = 4096;

	private static final Pattern ALLOWED = Pattern.compile("[A-Za-z0-9:_\\-.]+");

	private DeviceTokenRule() {
	}

	public static boolean valid(String token) {
		return token != null && !token.isEmpty() && token.length() <= MAX_LENGTH && ALLOWED.matcher(token).matches();
	}

}
