package com.glucomate.mission.domain;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/** 실험 기간: 시작일(수락한 날, 사용자 현지)이 1일째, days일째까지 */
public record MissionPeriod(LocalDate startDate, int days) {

	public MissionPeriod {
		if (startDate == null || days < 1) {
			throw new IllegalArgumentException("실험 기간이 맞지 않습니다");
		}
	}

	public LocalDate endDate() {
		return startDate.plusDays(days - 1L);
	}

	public boolean contains(LocalDate date) {
		return !date.isBefore(startDate) && !date.isAfter(endDate());
	}

	/** 마지막 날이 지났는지 */
	public boolean isOver(LocalDate today) {
		return today.isAfter(endDate());
	}

	/** 오늘이 몇 일째인지 (시작일이 1) */
	public int dayNumber(LocalDate today) {
		return (int) ChronoUnit.DAYS.between(startDate, today) + 1;
	}

}
