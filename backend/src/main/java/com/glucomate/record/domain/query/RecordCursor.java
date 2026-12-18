package com.glucomate.record.domain.query;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.Base64;
import java.util.Optional;

/**
 * 기록 목록의 다음 페이지 위치: 마지막으로 내려준 기록의 시각과 ID. 목록은 (시각, ID) 내림차순이라 이 위치보다
 * 앞선 기록부터 이어서 읽는다. 앱에는 URL에 그대로 넣을 수 있는 문자열로 내려준다.
 */
public record RecordCursor(Instant at, long id) {

	private static final String SEPARATOR = "|";

	public String encode() {
		var text = at + SEPARATOR + id;
		return Base64.getUrlEncoder().withoutPadding().encodeToString(text.getBytes(StandardCharsets.UTF_8));
	}

	/** 앱이 보낸 커서. 형식이 틀리면 빈 값 */
	public static Optional<RecordCursor> decode(String text) {
		if (text == null || text.isEmpty()) {
			return Optional.empty();
		}
		try {
			var decoded = new String(Base64.getUrlDecoder().decode(text), StandardCharsets.UTF_8);
			var parts = decoded.split("\\" + SEPARATOR, -1);
			if (parts.length != 2) {
				return Optional.empty();
			}
			long id = Long.parseLong(parts[1]);
			if (id < 1) {
				return Optional.empty();
			}
			return Optional.of(new RecordCursor(Instant.parse(parts[0]), id));
		}
		catch (IllegalArgumentException | DateTimeParseException ex) {
			// Base64 · 숫자 형식 오류 (NumberFormatException은 IllegalArgumentException)
			return Optional.empty();
		}
	}

}
