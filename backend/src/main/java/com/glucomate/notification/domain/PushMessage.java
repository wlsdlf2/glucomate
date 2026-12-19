package com.glucomate.notification.domain;

import java.util.HashMap;
import java.util.Map;

/**
 * 기기로 보낼 알림. 제목 · 본문에는 혈당 수치 · 약 이름 · 메모를 넣지 않는다 (유형별 고정 문구 + 끼니 · 시점 이름). 데이터는 앱이 알림을
 * 눌렀을 때 열 화면을 고르는 데 쓴다.
 */
public record PushMessage(String title, String body, Map<String, String> data) {

	public PushMessage {
		data = Map.copyOf(data);
	}

	public static PushMessage of(AlarmType type, String title, String body) {
		return new PushMessage(title, body, Map.of("type", type.name()));
	}

	public AlarmType type() {
		return AlarmType.valueOf(data.get("type"));
	}

	public PushMessage with(String key, Object value) {
		if (value == null) {
			return this;
		}
		var next = new HashMap<>(data);
		next.put(key, String.valueOf(value));
		return new PushMessage(title, body, next);
	}

	public String get(String key) {
		return data.get(key);
	}

}
