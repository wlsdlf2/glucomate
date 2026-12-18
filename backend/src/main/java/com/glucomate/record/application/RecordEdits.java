package com.glucomate.record.application;

import java.util.Optional;
import java.util.function.Supplier;

import org.springframework.orm.ObjectOptimisticLockingFailureException;

import com.glucomate.common.error.CommonErrorCode;
import com.glucomate.common.error.GlucomateException;
import com.glucomate.record.RecordErrorCode;

/**
 * 기록 수정 · 삭제 공통 확인 (혈당 · 식사 · 운동).
 */
final class RecordEdits {

	private RecordEdits() {
	}

	/** 그 사용자의 삭제되지 않은 기록. 없으면(남의 기록 · 삭제한 기록 포함) 404 */
	static <E> E found(Optional<E> record) {
		return record.orElseThrow(() -> new GlucomateException(CommonErrorCode.NOT_FOUND));
	}

	/** 앱이 읽어 온 version이 지금과 다르면 다른 기기가 먼저 수정한 것 → 409 */
	static void requireVersion(long current, long requested) {
		if (current != requested) {
			throw new GlucomateException(RecordErrorCode.RECORD_VERSION_CONFLICT);
		}
	}

	/**
	 * 저장을 바로 반영한다. version 확인을 함께 통과한 동시 요청은 DB 갱신(WHERE version = ?)에서 하나만 성공하고,
	 * 나머지는 409로 바꾼다.
	 */
	static <T> T flushed(Supplier<T> save) {
		try {
			return save.get();
		}
		catch (ObjectOptimisticLockingFailureException ex) {
			throw new GlucomateException(RecordErrorCode.RECORD_VERSION_CONFLICT);
		}
	}

}
