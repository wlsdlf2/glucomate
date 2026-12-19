package com.glucomate.mission.domain;

import static com.glucomate.mission.domain.MissionSamples.SEOUL;
import static com.glucomate.mission.domain.MissionSamples.SETTINGS;
import static com.glucomate.mission.domain.MissionSamples.START_DATE;
import static com.glucomate.mission.domain.MissionSamples.STARTS_AT;
import static com.glucomate.mission.domain.MissionSamples.day;
import static com.glucomate.mission.domain.MissionSamples.mission;
import static com.glucomate.mission.domain.MissionSamples.target;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.LocalDate;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.glucomate.mission.domain.MissionSamples.Records;

class MissionJudgeTest {

	final MissionJudge judge = new MissionJudge(SETTINGS);

	MissionProgress progress(ActiveMission mission, Records records) {
		return judge.progress(mission, records.build(), SEOUL);
	}

	@Nested
	@DisplayName("기간")
	class Period {

		@ParameterizedTest(name = "{0}일째 → 끝남 {1}")
		@CsvSource({ "1, false", "7, false", "8, true" })
		@DisplayName("수락한 날이 1일째, 7일째까지 진행하고 8일째 끝난다")
		void sevenDays(int dayNumber, boolean over) {
			var period = new MissionPeriod(START_DATE, 7);
			var today = START_DATE.plusDays(dayNumber - 1L);

			assertThat(period.isOver(today)).isEqualTo(over);
			assertThat(period.contains(today)).isNotEqualTo(over);
		}

		@Test
		@DisplayName("마지막 날은 시작일 + 6일, 오늘이 몇 일째인지 센다")
		void endDateAndDayNumber() {
			var period = new MissionPeriod(START_DATE, 7);

			assertThat(period.endDate()).isEqualTo(LocalDate.of(2026, 12, 20));
			assertThat(period.dayNumber(LocalDate.of(2026, 12, 16))).isEqualTo(3);
		}

	}

	@Nested
	@DisplayName("상태")
	class Status {

		static ActiveMission running() {
			return mission(1, target(MissionTemplate.M06, null));
		}

		@ParameterizedTest(name = "수행 {0}번 · {1}일째 → {2}")
		@CsvSource({ "2, 7, IN_PROGRESS", "3, 3, COMPLETED", "4, 7, COMPLETED", "2, 8, FAILED", "3, 8, COMPLETED",
				"0, 8, FAILED" })
		@DisplayName("수행한 날이 목표 횟수에 닿으면 끝남, 기간이 끝났는데 못 닿으면 못 채움")
		void statusAfter(int performed, int dayNumber, MissionStatus expected) {
			assertThat(judge.statusAfter(running(), performed, START_DATE.plusDays(dayNumber - 1L)))
				.isEqualTo(expected);
		}

	}

	@Nested
	@DisplayName("하루 수행")
	class Performed {

		@Test
		@DisplayName("하루에 여러 번 해도 1번, 날짜는 사용자 현지 날짜")
		void oncePerDay() {
			var records = new Records().fasting(START_DATE.plusDays(1), 7, 110);
			records.reading(day(2, 8, 0), 120);
			records.fasting(START_DATE.plusDays(2), 7, 112);

			var days = progress(mission(1, target(MissionTemplate.M06, null)), records).days();

			assertThat(days).extracting(PerformedDay::date)
				.containsExactly(START_DATE.plusDays(1), START_DATE.plusDays(2));
		}

		@Test
		@DisplayName("시작 시각 전 · 마지막 날 뒤의 기록은 세지 않는다")
		void onlyWithinPeriod() {
			var records = new Records().fasting(START_DATE, 7, 110) // 시작(09:00) 전
				.fasting(START_DATE.plusDays(7), 7, 110); // 8일째
			records.fastingDays.add(new MissionRecords.FastingDay(START_DATE, 110, STARTS_AT, 99));

			var days = progress(mission(1, target(MissionTemplate.M06, null)), records).days();

			assertThat(days).extracting(PerformedDay::recordId).containsExactly(99L);
		}

		@Test
		@DisplayName("M-01: 이 실험에 넣은 대상 끼니 식사의 탄수 정도가 평소보다 낮으면 수행")
		void m01() {
			var mission = mission(5, target(MissionTemplate.M01, MealKind.DINNER), CarbsLevel.HIGH);
			var records = new Records();
			var lower = records.meal(MealKind.DINNER, day(1, 19, 0), CarbsLevel.MEDIUM, null, 5L);
			records.meal(MealKind.DINNER, day(2, 19, 0), CarbsLevel.HIGH, null, 5L); // 평소와 같음
			records.meal(MealKind.DINNER, day(3, 19, 0), CarbsLevel.LOW, null, null); // 넣지 않음
			records.meal(MealKind.DINNER, day(4, 19, 0), CarbsLevel.LOW, null, 6L); // 다른 실험
			records.meal(MealKind.LUNCH, day(5, 12, 0), CarbsLevel.LOW, null, 5L); // 다른 끼니

			var progress = progress(mission, records);

			assertThat(progress.days()).extracting(PerformedDay::recordId).containsExactly(lower.id());
			assertThat(progress.mealIds()).containsExactly(lower.id());
		}

		@Test
		@DisplayName("M-01: '적게'이거나 정도를 적지 않았으면 수행, 평소를 모르면 넣은 식사는 모두 수행")
		void m01LowOrUnknown() {
			var records = new Records();
			var low = records.meal(MealKind.DINNER, day(1, 19, 0), CarbsLevel.LOW, null, 5L);
			var unknown = records.meal(MealKind.DINNER, day(2, 19, 0), null, null, 5L);
			var high = records.meal(MealKind.DINNER, day(3, 19, 0), CarbsLevel.HIGH, null, 5L);

			var usualLow = progress(mission(5, target(MissionTemplate.M01, MealKind.DINNER), CarbsLevel.LOW), records);
			var usualUnknown = progress(mission(5, target(MissionTemplate.M01, MealKind.DINNER), null), records);

			assertThat(usualLow.mealIds()).containsExactly(low.id(), unknown.id());
			assertThat(usualUnknown.mealIds()).containsExactly(low.id(), unknown.id(), high.id());
		}

		@Test
		@DisplayName("M-01 끼니 구분 없음: 간식이 아닌 끼니면 수행")
		void m01AnyMainMeal() {
			var records = new Records();
			var lunch = records.meal(MealKind.LUNCH, day(1, 12, 0), CarbsLevel.LOW, null, 5L);
			records.meal(MealKind.SNACK, day(2, 15, 0), CarbsLevel.LOW, null, 5L);

			var progress = progress(mission(5, target(MissionTemplate.M01, null), CarbsLevel.MEDIUM), records);

			assertThat(progress.mealIds()).containsExactly(lunch.id());
		}

		@ParameterizedTest(name = "식후 {0}분에 시작 → 수행 {1}")
		@CsvSource({ "0, true", "60, true", "61, false" })
		@DisplayName("M-02: 대상 끼니 식사 뒤 60분 안(포함)에 시작한 운동이 있으면 수행")
		void m02(int minutesAfter, boolean performed) {
			var records = new Records();
			var dinner = records.meal(MealKind.DINNER, day(2, 19, 0));
			records.exercise(dinner.eatenAt().plus(Duration.ofMinutes(minutesAfter)));

			var progress = progress(mission(1, target(MissionTemplate.M02, MealKind.DINNER)), records);

			assertThat(progress.mealIds().contains(dinner.id())).isEqualTo(performed);
		}

		@Test
		@DisplayName("M-02: 식사 전에 시작한 운동 · 다른 끼니는 세지 않고, 끼니 구분이 없으면 간식만 뺀다")
		void m02Scope() {
			var records = new Records();
			var lunch = records.meal(MealKind.LUNCH, day(1, 12, 0));
			records.exercise(day(1, 11, 50));
			var breakfast = records.meal(MealKind.BREAKFAST, day(2, 8, 0));
			records.exercise(day(2, 8, 20));
			var snack = records.meal(MealKind.SNACK, day(3, 15, 0));
			records.exercise(day(3, 15, 10));

			assertThat(progress(mission(1, target(MissionTemplate.M02, MealKind.DINNER)), records).mealIds()).isEmpty();
			assertThat(progress(mission(1, target(MissionTemplate.M02, null)), records).mealIds())
				.containsExactly(breakfast.id())
				.doesNotContain(lunch.id(), snack.id());
		}

		@Test
		@DisplayName("M-03: 이 실험에 넣은 식사의 메뉴가 대상 메뉴와 다르면 수행 (메뉴를 안 적었어도 수행)")
		void m03() {
			var mission = mission(4, new MissionTarget(MissionTemplate.M03, null, "MENU:7", "짜장면", null));
			var records = new Records();
			var other = records.meal(MealKind.LUNCH, day(1, 12, 0), null, 3L, 4L);
			records.meal(MealKind.LUNCH, day(2, 12, 0), null, 7L, 4L);
			var noMenu = records.meal(MealKind.DINNER, day(3, 19, 0), null, null, 4L);
			records.meal(MealKind.DINNER, day(4, 19, 0), null, 3L, null);

			assertThat(progress(mission, records).mealIds()).containsExactly(other.id(), noMenu.id());
		}

		@Test
		@DisplayName("M-04: 대상 끼니 식사에 식후 값이 연결되면 수행 (식전 값은 없어도 됨)")
		void m04() {
			var records = new Records();
			var dinner = records.meal(MealKind.DINNER, day(1, 19, 0));
			records.afterOnly(dinner, 150);
			records.meal(MealKind.DINNER, day(2, 19, 0));
			var lunch = records.meal(MealKind.LUNCH, day(3, 12, 0));
			records.pair(lunch, 100, 140);

			assertThat(progress(mission(1, target(MissionTemplate.M04, MealKind.DINNER)), records).days())
				.extracting(PerformedDay::recordId)
				.containsExactly(dinner.id());
			assertThat(progress(mission(1, target(MissionTemplate.M04, null)), records).days()).hasSize(2);
		}

		@ParameterizedTest(name = "{0}시 → 수행 {1}")
		@CsvSource({ "11, false", "12, true", "17, true", "18, false" })
		@DisplayName("M-05: 대상 시간대(시작 포함 · 끝 제외, 사용자 시각)에 잰 혈당이 있으면 수행")
		void m05(int hour, boolean performed) {
			var mission = mission(1,
					new MissionTarget(MissionTemplate.M05, null, "AFTERNOON", "오후", new HourRange(12, 18)));
			var records = new Records().reading(day(2, hour, 30), 150);

			assertThat(progress(mission, records).days().isEmpty()).isNotEqualTo(performed);
		}

		@Test
		@DisplayName("M-06: 그날 공복 기록이 있으면 수행")
		void m06() {
			var records = new Records().fasting(START_DATE.plusDays(1), 7, 110);
			records.reading(day(3, 7, 0), 110); // 공복이 아닌 혈당

			assertThat(progress(mission(1, target(MissionTemplate.M06, null)), records).days())
				.extracting(PerformedDay::date)
				.containsExactly(START_DATE.plusDays(1));
		}

		@ParameterizedTest(name = "{0}:{1} 저녁 → 수행 {2}")
		@CsvSource({ "19, 59, true", "20, 0, false" })
		@DisplayName("M-07 저녁 시각: 이 실험에 넣은 저녁을 기준 시각(20시) 전에 먹었으면 수행")
		void m07Time(int hour, int minute, boolean performed) {
			var mission = mission(3, new MissionTarget(MissionTemplate.M07, MealKind.DINNER, "DINNER_TIME", null, null));
			var records = new Records();
			records.meal(MealKind.DINNER, day(2, hour, minute), null, null, 3L);

			assertThat(progress(mission, records).days().isEmpty()).isNotEqualTo(performed);
		}

		@Test
		@DisplayName("M-07 저녁 탄수: 이 실험에 넣은 저녁의 탄수가 '많이'가 아니면 수행, 넣지 않은 저녁은 세지 않음")
		void m07Carbs() {
			var mission = mission(3,
					new MissionTarget(MissionTemplate.M07, MealKind.DINNER, "DINNER_CARBS", null, null));
			var records = new Records();
			var medium = records.meal(MealKind.DINNER, day(1, 19, 0), CarbsLevel.MEDIUM, null, 3L);
			records.meal(MealKind.DINNER, day(2, 19, 0), CarbsLevel.HIGH, null, 3L);
			records.meal(MealKind.DINNER, day(3, 19, 0), CarbsLevel.LOW, null, null);

			assertThat(progress(mission, records).days()).extracting(PerformedDay::recordId)
				.containsExactly(medium.id());
		}

	}

	@Nested
	@DisplayName("평소 탄수 정도")
	class UsualCarbs {

		@Test
		@DisplayName("시작 전 30일 대상 끼니에서 가장 많이 적은 정도, 같으면 높은 쪽")
		void mostFrequent() {
			var records = new Records();
			records.meal(MealKind.DINNER, day(-1, 19, 0), CarbsLevel.MEDIUM, null, null);
			records.meal(MealKind.DINNER, day(-2, 19, 0), CarbsLevel.HIGH, null, null);
			records.meal(MealKind.DINNER, day(-3, 19, 0), CarbsLevel.LOW, null, null);
			records.meal(MealKind.DINNER, day(-4, 19, 0), CarbsLevel.LOW, null, null);
			records.meal(MealKind.LUNCH, day(-5, 12, 0), CarbsLevel.HIGH, null, null);
			records.meal(MealKind.DINNER, day(-40, 19, 0), CarbsLevel.HIGH, null, null);
			records.meal(MealKind.DINNER, day(-41, 19, 0), CarbsLevel.HIGH, null, null);

			assertThat(judge.usualCarbs(target(MissionTemplate.M01, MealKind.DINNER), records.build(), STARTS_AT))
				.isEqualTo(CarbsLevel.LOW);
			records.meal(MealKind.DINNER, day(-6, 19, 0), CarbsLevel.HIGH, null, null);
			assertThat(judge.usualCarbs(target(MissionTemplate.M01, MealKind.DINNER), records.build(), STARTS_AT))
				.isEqualTo(CarbsLevel.HIGH);
		}

		@Test
		@DisplayName("탄수를 적은 식사가 없으면 모름")
		void unknown() {
			var records = new Records();
			records.meal(MealKind.DINNER, day(-1, 19, 0));

			assertThat(judge.usualCarbs(target(MissionTemplate.M01, MealKind.DINNER), records.build(), STARTS_AT))
				.isNull();
		}

	}

}
