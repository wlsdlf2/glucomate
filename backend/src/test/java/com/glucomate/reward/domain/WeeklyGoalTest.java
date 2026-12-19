package com.glucomate.reward.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class WeeklyGoalTest {

	final WeeklyGoal goal = new WeeklyGoal(RewardSamples.SETTINGS);

	static Set<LocalDate> days(int count) {
		var monday = LocalDate.of(2026, 12, 14);
		return IntStream.range(0, count).mapToObj(monday::plusDays).collect(Collectors.toSet());
	}

	@ParameterizedTest(name = "기록한 날 {0}일 → 달성 {1}")
	@CsvSource({ "2, false", "3, true", "7, true" })
	@DisplayName("한 주에 기록한 날이 3일(reward.weekly-goal-days) 이상이면 달성")
	void reached(int recordedDays, boolean expected) {
		assertThat(goal.reached(WeeklyGoal.weekOf(LocalDate.of(2026, 12, 16)), days(recordedDays))).isEqualTo(expected);
	}

	@Test
	@DisplayName("그 주 밖의 날은 세지 않는다")
	void onlyDaysInWeek() {
		var week = WeeklyGoal.weekOf(LocalDate.of(2026, 12, 16));
		var days = Set.of(LocalDate.of(2026, 12, 13), LocalDate.of(2026, 12, 14), LocalDate.of(2026, 12, 21),
				LocalDate.of(2026, 12, 20));

		assertThat(goal.reached(week, days)).isFalse();
	}

	@ParameterizedTest(name = "{0} → {1}")
	@CsvSource({ "2026-12-14, 2026-W51", "2026-12-20, 2026-W51", "2026-12-21, 2026-W52", "2027-01-01, 2026-W53" })
	@DisplayName("주는 월요일에 시작하고 ISO 주 번호로 멱등 키를 만든다 (WEEKLY:2026-W51)")
	void weekKey(LocalDate date, String expected) {
		assertThat(WeeklyGoal.weekKey(date)).isEqualTo(expected);
	}

	@Test
	@DisplayName("그 주의 월요일 ~ 일요일")
	void weekRange() {
		var range = WeeklyGoal.weekOf(LocalDate.of(2026, 12, 16));

		assertThat(range.first()).isEqualTo(LocalDate.of(2026, 12, 14));
		assertThat(range.last()).isEqualTo(LocalDate.of(2026, 12, 20));
	}

}
