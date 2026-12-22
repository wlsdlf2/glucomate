package com.glucomate.insight.domain.dashboard;

import java.time.LocalDate;

/** 오늘을 포함한 최근 days일 (둘 다 포함) */
public record DashboardPeriod(LocalDate from, LocalDate to, int days) {

	public static DashboardPeriod endingOn(LocalDate today, int days) {
		if (days < 1) {
			throw new IllegalArgumentException("glucomate.dashboard 기간은 1일 이상이어야 합니다");
		}
		return new DashboardPeriod(today.minusDays(days - 1L), today, days);
	}

	/** 비교하는 앞 기간의 첫날 (끝은 from 전날) */
	public LocalDate previousFrom() {
		return from.minusDays(days);
	}

	public boolean contains(LocalDate date) {
		return !date.isBefore(from) && !date.isAfter(to);
	}

}
