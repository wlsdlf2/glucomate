package com.glucomate.medication.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class MedicationRulesTest {

	static final MedicationSettings SETTINGS = new MedicationSettings(8, 3, 20);

	final MedicationRules rules = new MedicationRules(SETTINGS);

	static ScheduleSpec daily(MedicationSlot slot) {
		return new ScheduleSpec(slot, null, List.of(), RepeatType.DAILY, Set.of());
	}

	static List<String> codes(List<MedicationRules.Violation> violations) {
		return violations.stream().map(v -> v.field() + ":" + v.code()).toList();
	}

	@Nested
	class Validate {

		@Test
		@DisplayName("매일 · 정해진 시점 · 별칭 없음은 맞는 일정")
		void valid() {
			assertThat(rules.validate(daily(MedicationSlot.AFTER_BREAKFAST))).isEmpty();
		}

		@Test
		@DisplayName("직접 시각(CUSTOM)은 시각이 있어야 하고, 다른 시점은 시각이 없어야 한다")
		void customTime() {
			assertThat(codes(rules.validate(daily(MedicationSlot.CUSTOM)))).containsExactly("customTime:REQUIRED");
			assertThat(rules.validate(new ScheduleSpec(MedicationSlot.CUSTOM, LocalTime.of(21, 30), List.of(),
					RepeatType.DAILY, Set.of())))
				.isEmpty();
			assertThat(codes(rules.validate(new ScheduleSpec(MedicationSlot.BEDTIME, LocalTime.of(22, 0), List.of(),
					RepeatType.DAILY, Set.of()))))
				.containsExactly("customTime:NOT_ALLOWED");
		}

		@ParameterizedTest(name = "{0} 요일 {1}개 → {2}")
		@CsvSource({ "DAILY, 0, ''", "DAILY, 1, daysOfWeek:NOT_ALLOWED", "DAYS_OF_WEEK, 0, daysOfWeek:REQUIRED",
				"DAYS_OF_WEEK, 1, ''", "DAYS_OF_WEEK, 7, ''", "WEEKLY, 0, daysOfWeek:ONE_DAY",
				"WEEKLY, 1, ''", "WEEKLY, 2, daysOfWeek:ONE_DAY" })
		@DisplayName("매일은 요일 없음, 특정 요일은 1개 이상, 주 1회는 정확히 1개")
		void days(RepeatType repeat, int count, String expected) {
			var days = Set.of(DayOfWeek.values()).stream().sorted().limit(count).collect(java.util.stream.Collectors.toSet());
			var violations = codes(
					rules.validate(new ScheduleSpec(MedicationSlot.AFTER_DINNER, null, List.of(), repeat, days)));

			assertThat(violations).isEqualTo(expected.isEmpty() ? List.of() : List.of(expected));
		}

		@ParameterizedTest(name = "별칭 {0}개 → {1}")
		@CsvSource({ "3, true", "4, false" })
		@DisplayName("별칭은 3개까지")
		void labelCount(int count, boolean ok) {
			var labels = java.util.stream.IntStream.range(0, count).mapToObj(i -> "약" + i).toList();

			assertThat(rules.validate(new ScheduleSpec(MedicationSlot.AFTER_LUNCH, null, labels, RepeatType.DAILY,
					Set.of())))
				.hasSize(ok ? 0 : 1);
		}

		@ParameterizedTest(name = "{0}자 → {1}")
		@CsvSource({ "20, true", "21, false", "0, false" })
		@DisplayName("별칭 하나는 1자 이상 20자까지 (앞뒤 공백 뺀 길이)")
		void labelLength(int length, boolean ok) {
			var label = " " + "가".repeat(length) + " ";

			assertThat(rules.validate(new ScheduleSpec(MedicationSlot.AFTER_LUNCH, null, List.of(label),
					RepeatType.DAILY, Set.of())))
				.hasSize(ok ? 0 : 1);
		}

		@ParameterizedTest(name = "활성 일정 {0}개일 때 하나 더 → {1}")
		@CsvSource({ "7, true", "8, false" })
		@DisplayName("활성 일정은 8개까지")
		void maxSchedules(int active, boolean ok) {
			assertThat(rules.canAdd(active)).isEqualTo(ok);
		}

	}

	@Nested
	class Due {

		// 2026-12-14 월 ~ 12-20 일
		@ParameterizedTest(name = "{0} {1} {2} → {3}")
		@CsvSource({ "DAILY, '', 2026-12-16, true", "DAYS_OF_WEEK, 'MONDAY,WEDNESDAY', 2026-12-16, true",
				"DAYS_OF_WEEK, 'MONDAY,WEDNESDAY', 2026-12-17, false", "WEEKLY, SUNDAY, 2026-12-20, true",
				"WEEKLY, SUNDAY, 2026-12-19, false" })
		@DisplayName("그날 해당하는지: 매일은 늘, 특정 요일 · 주 1회는 그 요일만")
		void dueOn(RepeatType repeat, String days, LocalDate date, boolean expected) {
			Set<DayOfWeek> set = days.isBlank() ? Set.of()
					: java.util.Arrays.stream(days.split(",")).map(DayOfWeek::valueOf).collect(java.util.stream.Collectors.toSet());

			assertThat(new ScheduleSpec(MedicationSlot.AFTER_DINNER, null, List.of(), repeat, set).dueOn(date))
				.isEqualTo(expected);
		}

	}

	@Nested
	class SameSlot {

		@Test
		@DisplayName("같은 시점이면 같은 자리, 직접 시각은 시각까지 같아야 같은 자리")
		void sameSlot() {
			assertThat(daily(MedicationSlot.BEDTIME).sameSlot(daily(MedicationSlot.BEDTIME))).isTrue();
			assertThat(daily(MedicationSlot.BEDTIME).sameSlot(daily(MedicationSlot.WAKE_UP))).isFalse();
			var nine = new ScheduleSpec(MedicationSlot.CUSTOM, LocalTime.of(21, 0), List.of(), RepeatType.DAILY, Set.of());
			var ten = new ScheduleSpec(MedicationSlot.CUSTOM, LocalTime.of(22, 0), List.of(), RepeatType.DAILY, Set.of());
			assertThat(nine.sameSlot(nine)).isTrue();
			assertThat(nine.sameSlot(ten)).isFalse();
		}

		@Test
		@DisplayName("별칭은 앞뒤 공백을 지워 비교한다")
		void normalized() {
			var a = new ScheduleSpec(MedicationSlot.BEDTIME, null, List.of(" 저녁 약 "), RepeatType.DAILY, Set.of());
			var b = new ScheduleSpec(MedicationSlot.BEDTIME, null, List.of("저녁 약"), RepeatType.DAILY, Set.of());

			assertThat(a.normalized()).isEqualTo(b.normalized());
		}

	}

	@Nested
	class Check {

		@ParameterizedTest(name = "{0} (오늘 2026-12-16) → {1}")
		@CsvSource({ "2026-12-16, true", "2026-12-15, false", "2026-12-17, false" })
		@DisplayName("체크 · 수정은 오늘(사용자 현지)만")
		void editable(LocalDate date, boolean expected) {
			assertThat(rules.editable(date, LocalDate.of(2026, 12, 16))).isEqualTo(expected);
		}

	}

	@Test
	@DisplayName("설정값이 1 미만이면 시작하지 않는다")
	void settings() {
		org.assertj.core.api.Assertions.assertThatThrownBy(() -> new MedicationSettings(0, 3, 20))
			.isInstanceOf(IllegalArgumentException.class);
	}

}
