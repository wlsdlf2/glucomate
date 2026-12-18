package com.glucomate.record.domain.pairing;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

/**
 * 시각 범위 [from, until). 기록 시각은 마이크로초 단위로 저장하므로, 양 끝을 포함하는 범위는 끝에 1마이크로초를 더해 만든다.
 */
public record TimeRange(Instant from, Instant until) {

	/** 양 끝을 포함하는 범위 [from, to] */
	static TimeRange closed(Instant from, Instant to) {
		return new TimeRange(from, to.plus(1, ChronoUnit.MICROS));
	}

	public boolean contains(Instant at) {
		return !at.isBefore(from) && at.isBefore(until);
	}

}
