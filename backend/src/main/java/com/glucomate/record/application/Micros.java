package com.glucomate.record.application;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

/**
 * DB(timestamptz)는 마이크로초까지 저장하므로, 저장 · 재전송 비교 전에 시각을 같은 정밀도로 맞춘다.
 */
final class Micros {

	private Micros() {
	}

	static Instant of(Instant instant) {
		return instant == null ? null : instant.truncatedTo(ChronoUnit.MICROS);
	}

}
