package com.glucomate.record.domain.query;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@DisplayName("기록 목록 커서")
class RecordCursorTest {

	@Test
	@DisplayName("만든 커서를 다시 읽으면 같은 시각(마이크로초까지) · ID")
	void roundTrip() {
		var cursor = new RecordCursor(Instant.parse("2026-12-16T08:30:00.123456Z"), 9031);

		assertThat(RecordCursor.decode(cursor.encode())).contains(cursor);
	}

	@Test
	@DisplayName("커서는 URL에 그대로 넣을 수 있는 글자만 쓴다 (base64url, 패딩 없음)")
	void urlSafe() {
		var encoded = new RecordCursor(Instant.parse("2026-12-16T08:30:00Z"), 1).encode();

		assertThat(encoded).isNotEmpty().matches("[A-Za-z0-9_-]+");
	}

	@ParameterizedTest(name = "\"{0}\"는 잘못된 커서")
	@ValueSource(strings = { "", "!!!", "abc" })
	@DisplayName("base64url이 아니거나 내용이 비면 잘못된 커서")
	void notBase64(String text) {
		assertThat(RecordCursor.decode(text)).isEmpty();
	}

	@ParameterizedTest(name = "\"{0}\"를 담은 커서는 잘못된 커서")
	@ValueSource(strings = { "2026-12-16T08:30:00Z", "2026-12-16T08:30:00Z|", "2026-12-16T08:30:00Z|x",
			"어제|1", "2026-12-16T08:30:00Z|0", "2026-12-16T08:30:00Z|-1", "2026-12-16T08:30:00Z|1|2" })
	@DisplayName("시각 · ID 형식이 틀리거나 ID가 1보다 작으면 잘못된 커서")
	void badContent(String content) {
		var text = Base64.getUrlEncoder().withoutPadding().encodeToString(content.getBytes(StandardCharsets.UTF_8));

		assertThat(RecordCursor.decode(text)).isEmpty();
	}

	@Test
	@DisplayName("null은 잘못된 커서")
	void nullText() {
		assertThat(RecordCursor.decode(null)).isEmpty();
	}

}
