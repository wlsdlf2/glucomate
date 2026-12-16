package com.glucomate.common.error;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

/**
 * 로그용 예외 복사본: 예외 종류와 스택 트레이스(발생 위치)는 그대로 두고 메시지만 지운다.
 * 원인 예외(cause)도 같은 방식으로 바꾼다.
 * <p>
 * 예외 메시지에는 DB 제약 위반 행처럼 혈당 수치 · 메모가 들어갈 수 있어 로그에 그대로 남기지 않는다.
 */
final class RedactedException extends RuntimeException {

	private RedactedException(Throwable original, RedactedException cause) {
		super(original.getClass().getName() + " (메시지 생략)", cause, false, true);
		setStackTrace(original.getStackTrace());
	}

	static RedactedException of(Throwable original) {
		return redact(original, Collections.newSetFromMap(new IdentityHashMap<>()));
	}

	private static RedactedException redact(Throwable original, Set<Throwable> seen) {
		seen.add(original);
		var cause = original.getCause();
		// cause가 자기 자신을 다시 가리키는 고리는 끊는다
		var redactedCause = (cause == null || seen.contains(cause)) ? null : redact(cause, seen);
		return new RedactedException(original, redactedCause);
	}
}
