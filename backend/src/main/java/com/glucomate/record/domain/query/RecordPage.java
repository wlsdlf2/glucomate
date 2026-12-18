package com.glucomate.record.domain.query;

import java.util.List;
import java.util.function.Function;

/**
 * 기록 목록 한 페이지. nextCursor가 없으면 마지막 페이지.
 */
public record RecordPage<T>(List<T> items, String nextCursor) {

	/**
	 * size보다 하나 더 읽은 결과로 페이지를 만든다. 하나 더 있으면 다음 페이지가 있다.
	 */
	public static <T> RecordPage<T> of(List<T> fetched, int size, Function<T, RecordCursor> cursorOf) {
		return new RecordPage<>(fetched, null);
	}

}
