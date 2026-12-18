package com.glucomate.record.domain.query;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("기록 목록 한 페이지")
class RecordPageTest {

	record Row(long id, Instant at) {
	}

	static final Instant AT = Instant.parse("2026-12-16T00:00:00Z");

	/** 최신순으로 읽은 기록 n건 (ID n..1) */
	static List<Row> rows(int n) {
		return java.util.stream.LongStream.rangeClosed(1, n)
			.map(i -> n + 1 - i)
			.mapToObj(id -> new Row(id, AT.plusSeconds(id)))
			.toList();
	}

	static RecordPage<Row> pageOf(List<Row> fetched, int size) {
		return RecordPage.of(fetched, size, row -> new RecordCursor(row.at(), row.id()));
	}

	@Test
	@DisplayName("size보다 하나 더 읽혔으면 size건만 담고, 마지막으로 담은 기록 위치를 다음 커서로 준다")
	void hasNext() {
		var page = pageOf(rows(4), 3);

		assertThat(page.items()).extracting(Row::id).containsExactly(4L, 3L, 2L);
		assertThat(RecordCursor.decode(page.nextCursor())).contains(new RecordCursor(AT.plusSeconds(2), 2));
	}

	@Test
	@DisplayName("정확히 size건이면 마지막 페이지 (다음 커서 없음)")
	void exactlySize() {
		var page = pageOf(rows(3), 3);

		assertThat(page.items()).hasSize(3);
		assertThat(page.nextCursor()).isNull();
	}

	@Test
	@DisplayName("size보다 적으면 마지막 페이지")
	void fewer() {
		var page = pageOf(rows(1), 3);

		assertThat(page.items()).hasSize(1);
		assertThat(page.nextCursor()).isNull();
	}

	@Test
	@DisplayName("기록이 없으면 빈 목록, 다음 커서 없음")
	void empty() {
		var page = pageOf(List.of(), 3);

		assertThat(page.items()).isEmpty();
		assertThat(page.nextCursor()).isNull();
	}

}
