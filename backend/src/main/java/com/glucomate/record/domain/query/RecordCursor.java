package com.glucomate.record.domain.query;

import java.time.Instant;
import java.util.Optional;

/**
 * 기록 목록의 다음 페이지 위치: 마지막으로 내려준 기록의 시각과 ID. 목록은 (시각, ID) 내림차순이라 이 위치보다
 * 앞선 기록부터 이어서 읽는다. 앱에는 URL에 그대로 넣을 수 있는 문자열로 내려준다.
 */
public record RecordCursor(Instant at, long id) {

	public String encode() {
		return "";
	}

	/** 앱이 보낸 커서. 형식이 틀리면 빈 값 */
	public static Optional<RecordCursor> decode(String text) {
		return Optional.empty();
	}

}
