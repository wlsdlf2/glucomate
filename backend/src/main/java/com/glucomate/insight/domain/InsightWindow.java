package com.glucomate.insight.domain;

import java.time.Instant;
import java.time.LocalDate;

/** 계산 기간 [from, to): 사용자 타임존의 firstDay 자정 ~ lastDay 다음 날 자정 */
public record InsightWindow(LocalDate firstDay, LocalDate lastDay, Instant from, Instant to) {

	public boolean contains(Instant at) {
		return !at.isBefore(from) && at.isBefore(to);
	}

}
