package com.glucomate.reward.domain;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.IsoFields;
import java.time.temporal.TemporalAdjusters;
import java.util.Set;

/** 이번 주 목표: 한 주(사용자 현지 월 ~ 일)에 기록한 날이 기준 이상 */
public class WeeklyGoal {

	private final RewardSettings settings;

	public WeeklyGoal(RewardSettings settings) {
		this.settings = settings;
	}

	public boolean reached(Set<LocalDate> recordedDays) {
		return recordedDays.size() >= settings.weeklyGoalDays();
	}

	/** 멱등 키용 ISO 주 (예: 2026-W51) */
	public static String weekKey(LocalDate date) {
		return "%d-W%02d".formatted(date.get(IsoFields.WEEK_BASED_YEAR), date.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR));
	}

	public static Week weekOf(LocalDate date) {
		var monday = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
		return new Week(monday, monday.plusDays(6));
	}

	public record Week(LocalDate first, LocalDate last) {
	}

}
