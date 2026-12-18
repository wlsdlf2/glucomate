package com.glucomate.record.domain.fasting;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

import com.glucomate.record.domain.query.QueryRule;
import com.glucomate.record.domain.query.QueryViolation;

/**
 * 일별 공복 조회 기간 규칙: 날짜, from · to 모두 포함, 최대 maxDays일. 페이지가 없어 기간 길이에 상한을 둔다.
 */
public class FastingQueryPolicy {

	private final int maxDays;

	public FastingQueryPolicy(int maxDays) {
		this.maxDays = maxDays;
	}

	/** 규칙에 맞지 않는 항목. 비어 있으면 조회할 수 있다 */
	public List<QueryViolation> violations(LocalDate from, LocalDate to) {
		if (!to.isBefore(LocalDate.MAX)) {
			return List.of(new QueryViolation("to", QueryRule.DATE_OUT_OF_RANGE));
		}
		if (to.isBefore(from)) {
			return List.of(new QueryViolation("to", QueryRule.PERIOD_INVALID));
		}
		if (ChronoUnit.DAYS.between(from, to) + 1 > maxDays) {
			return List.of(new QueryViolation("to", QueryRule.PERIOD_TOO_LONG));
		}
		return List.of();
	}

}
