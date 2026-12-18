package com.glucomate.insight.domain;

import static com.glucomate.insight.domain.Samples.TODAY;
import static com.glucomate.insight.domain.Samples.at;
import static com.glucomate.insight.domain.Samples.fasting;
import static com.glucomate.insight.domain.Samples.readings;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@DisplayName("혈당 · 공복 인사이트 (I-05 ~ I-07)")
class GlucoseInsightsTest {

	final InsightEngine engine = new InsightEngine(Samples.SETTINGS);

	List<InsightResult> results(InsightData data, InsightType type) {
		return engine.calculate(data).results().stream().filter(r -> r.type() == type).toList();
	}

	static List<GlucoseSample> many(int count, int hour, int value, ReadingContext context) {
		return IntStream.range(0, count)
			.mapToObj(i -> new GlucoseSample(at(TODAY.minusDays(i % 20), hour, 0), value, context))
			.toList();
	}

	@Nested
	@DisplayName("I-05 목표 범위 이탈 시간대")
	class OutOfRange {

		@Test
		@DisplayName("총 19건이면 만들지 않고 20건이면 만든다, 범위 밖 비율이 가장 높은 시간대를 제목으로")
		void minSamples() {
			var nineteen = new ArrayList<GlucoseSample>();
			nineteen.addAll(many(10, 8, 100, ReadingContext.FASTING)); // 오전, 공복 목표 안
			nineteen.addAll(many(9, 14, 200, ReadingContext.AFTER_MEAL)); // 오후, 식후 목표(180) 밖
			var twenty = new ArrayList<>(nineteen);
			twenty.add(new GlucoseSample(at(TODAY, 14, 30), 150, ReadingContext.AFTER_MEAL));

			assertThat(results(readings(nineteen), InsightType.I05)).isEmpty();
			assertThat(results(readings(twenty), InsightType.I05)).singleElement().satisfies(r -> {
				assertThat(r.headline()).isEqualTo("오후에 잰 값이 목표 범위 밖인 경우가 가장 많았어요");
				assertThat(r.sampleSize()).isEqualTo(20);
				assertThat(r.groups()).extracting(InsightGroup::key, InsightGroup::value, InsightGroup::count)
					.containsExactly(org.assertj.core.groups.Tuple.tuple("DAWN", 0, 0),
							org.assertj.core.groups.Tuple.tuple("MORNING", 0, 10),
							org.assertj.core.groups.Tuple.tuple("AFTERNOON", 90, 10),
							org.assertj.core.groups.Tuple.tuple("EVENING", 0, 0));
			});
		}

		@ParameterizedTest(name = "{0}:{1} → {2}")
		@CsvSource({ "5, 59, DAWN", "6, 0, MORNING", "11, 59, MORNING", "12, 0, AFTERNOON", "17, 59, AFTERNOON",
				"18, 0, EVENING", "23, 59, EVENING", "0, 0, DAWN" })
		@DisplayName("시간대는 사용자 시각 0 · 6 · 12 · 18시에 나뉜다")
		void slots(int hour, int minute, String slot) {
			var list = new ArrayList<>(many(19, 9, 100, ReadingContext.FASTING));
			list.add(new GlucoseSample(at(TODAY, hour, minute), 50, ReadingContext.OTHER));

			assertThat(results(readings(list), InsightType.I05)).singleElement().satisfies(r -> assertThat(r.groups())
				.filteredOn(g -> g.key().equals(slot))
				.singleElement()
				.satisfies(g -> assertThat(g.value()).isGreaterThan(0)));
		}

		@ParameterizedTest(name = "{0} {1} → 범위 밖 {2}")
		@CsvSource({ "FASTING, 131, true", "FASTING, 130, false", "BEFORE_MEAL, 131, true", "AFTER_MEAL, 131, false",
				"AFTER_MEAL, 181, true", "BEDTIME, 181, true", "OTHER, 79, true", "EXERCISE, 80, false" })
		@DisplayName("공복 · 식전은 공복 목표, 나머지는 식후 목표로 본다")
		void targets(ReadingContext context, int value, boolean out) {
			var list = new ArrayList<>(many(19, 9, 100, ReadingContext.FASTING));
			list.add(new GlucoseSample(at(TODAY, 20, 0), value, context));

			var evening = results(readings(list), InsightType.I05).getFirst()
				.groups()
				.stream()
				.filter(g -> g.key().equals("EVENING"))
				.findFirst()
				.orElseThrow();
			assertThat(evening.value()).isEqualTo(out ? 100 : 0);
		}

		@Test
		@DisplayName("범위 밖 측정이 없으면 그렇게 적는다")
		void allInRange() {
			assertThat(results(readings(many(20, 9, 100, ReadingContext.FASTING)), InsightType.I05)).singleElement()
				.satisfies(r -> assertThat(r.headline()).isEqualTo("최근 측정값이 모두 목표 범위 안이었어요"));
		}

	}

	@Nested
	@DisplayName("I-06 공복 혈당 추이")
	class FastingTrend {

		static List<FastingSample> days(int fromDaysAgo, int toDaysAgo, int value) {
			var list = new ArrayList<FastingSample>();
			for (int d = fromDaysAgo; d <= toDaysAgo; d++) {
				list.add(new FastingSample(TODAY.minusDays(d), value));
			}
			return list;
		}

		@Test
		@DisplayName("기간별 3건이면 만들지 않고 4건이면 만든다 (최근 7일 = 오늘 ~ 6일 전, 그 전 7일 = 7 ~ 13일 전)")
		void minSamples() {
			var recent = days(3, 6, 105); // 4건
			var three = Samples.concat(recent, days(11, 13, 110)); // 그 전 3건
			var four = Samples.concat(recent, days(10, 13, 110));

			assertThat(results(fasting(three, List.of()), InsightType.I06)).isEmpty();
			assertThat(results(fasting(four, List.of()), InsightType.I06)).singleElement().satisfies(r -> {
				assertThat(r.headline()).isEqualTo("최근 7일 공복 평균은 그 전 7일보다 5 낮아요");
				assertThat(r.periodStart()).isEqualTo(TODAY.minusDays(13));
				assertThat(r.groups()).extracting(InsightGroup::key, InsightGroup::value, InsightGroup::count)
					.containsExactly(org.assertj.core.groups.Tuple.tuple("RECENT", 105, 4),
							org.assertj.core.groups.Tuple.tuple("PREVIOUS", 110, 4),
							org.assertj.core.groups.Tuple.tuple("RECENT_IN_RANGE_PERCENT", 100, 4));
			});
		}

		@Test
		@DisplayName("14일 전 값은 어느 기간에도 들지 않는다")
		void boundary() {
			var list = Samples.concat(days(0, 3, 120), days(7, 9, 110), List.of(new FastingSample(TODAY.minusDays(14), 90)));

			assertThat(results(fasting(list, List.of()), InsightType.I06)).isEmpty();
		}

		@Test
		@DisplayName("비교 기간 길이는 설정을 따르고 문구도 맞춘다")
		void periodFromSettings() {
			var s = Samples.SETTINGS;
			var threeDays = new InsightEngine(new InsightSettings(s.windowDays(), s.minCarbBucket(), s.minMealType(),
					s.minExerciseGroup(), s.minMenu(), s.minOutOfRange(), 2, s.minDinnerFasting(), s.carbLowMaxG(),
					s.carbMediumMaxG(), s.slotStartHours(), s.dinnerCutoffHour(), 3));
			var list = Samples.concat(days(0, 2, 100), days(3, 5, 104), List.of(new FastingSample(TODAY.minusDays(6), 300)));

			assertThat(threeDays.calculate(fasting(list, List.of())).results()).filteredOn(r -> r.type() == InsightType.I06)
				.singleElement()
				.satisfies(r -> {
					assertThat(r.headline()).isEqualTo("최근 3일 공복 평균은 그 전 3일보다 4 낮아요");
					assertThat(r.periodStart()).isEqualTo(TODAY.minusDays(5));
				});
		}

		@ParameterizedTest(name = "최근 {0} · 그 전 {1}")
		@CsvSource(delimiter = '|', value = { "120|110|최근 7일 공복 평균은 그 전 7일보다 10 높아요",
				"110|110|최근 7일 공복 평균은 그 전 7일과 같아요" })
		@DisplayName("차이 방향대로 적는다")
		void wording(int recent, int previous, String headline) {
			var list = Samples.concat(days(0, 3, recent), days(7, 10, previous));

			assertThat(results(fasting(list, List.of()), InsightType.I06)).singleElement()
				.satisfies(r -> assertThat(r.headline()).isEqualTo(headline));
		}

	}

	@Nested
	@DisplayName("I-07 전날 저녁과 다음 날 공복")
	class DinnerFasting {

		/** n일 전 저녁(hour:minute) + 다음 날 공복 값 */
		static void night(List<MealSample> meals, List<FastingSample> days, int daysAgo, int hour, int minute,
				CarbsLevel carbs, int nextFasting) {
			LocalDate dinnerDay = TODAY.minusDays(daysAgo);
			meals.add(new MealSample(MealKind.DINNER, at(dinnerDay, hour, minute), carbs, null, null, null, null, null,
					false));
			days.add(new FastingSample(dinnerDay.plusDays(1), nextFasting));
		}

		@Test
		@DisplayName("그룹당 3건이면 만들지 않고 4건이면 만든다: 20시 전 · 이후 비교")
		void time() {
			var meals = new ArrayList<MealSample>();
			var days = new ArrayList<FastingSample>();
			for (int i = 1; i <= 4; i++) {
				night(meals, days, i, 19, 59, null, 100);
			}
			for (int i = 5; i <= 7; i++) {
				night(meals, days, i, 20, 0, null, 109);
			}

			assertThat(results(fasting(days, meals), InsightType.I07)).isEmpty();
			night(meals, days, 8, 21, 0, null, 109);
			assertThat(results(fasting(days, meals), InsightType.I07)).singleElement().satisfies(r -> {
				assertThat(r.subjectKey()).isEqualTo("DINNER_TIME");
				assertThat(r.headline()).isEqualTo("저녁을 20시 전에 먹은 다음 날, 공복이 평균 9 낮았어요");
				assertThat(r.groups()).extracting(InsightGroup::key).containsExactly("BEFORE_CUTOFF", "AFTER_CUTOFF");
			});
		}

		@Test
		@DisplayName("탄수 많이 · 적게 · 보통으로도 비교하고, 탄수 정보가 없는 저녁은 이 비교에서 뺀다")
		void carbs() {
			var meals = new ArrayList<MealSample>();
			var days = new ArrayList<FastingSample>();
			for (int i = 1; i <= 4; i++) {
				night(meals, days, i, 19, 0, CarbsLevel.HIGH, 118);
			}
			for (int i = 5; i <= 6; i++) {
				night(meals, days, i, 19, 0, CarbsLevel.LOW, 104);
			}
			for (int i = 7; i <= 8; i++) {
				night(meals, days, i, 19, 0, CarbsLevel.MEDIUM, 108);
			}
			night(meals, days, 9, 19, 0, null, 150);

			assertThat(results(fasting(days, meals), InsightType.I07)).filteredOn(r -> r.subjectKey().equals("DINNER_CARBS"))
				.singleElement()
				.satisfies(r -> assertThat(r.headline()).isEqualTo("저녁 탄수화물이 많았던 다음 날, 공복이 평균 12 높았어요"));
		}

		@Test
		@DisplayName("다음 날 공복 값이 없는 저녁은 세지 않는다")
		void needsNextDay() {
			var meals = new ArrayList<MealSample>();
			var days = new ArrayList<FastingSample>();
			for (int i = 1; i <= 4; i++) {
				night(meals, days, i, 19, 0, null, 100);
				night(meals, new ArrayList<>(), i + 10, 21, 0, null, 0);
			}

			assertThat(results(fasting(days, meals), InsightType.I07)).isEmpty();
		}

	}

	@Test
	@DisplayName("계산 기간은 30일 전 포함 · 31일 전 제외 (사용자 타임존의 날짜)")
	void window() {
		var window = Samples.SETTINGS.windowFor(TODAY, Samples.SEOUL);

		assertThat(window.from()).isEqualTo(at(LocalDate.of(2026, 11, 16), 0, 0));
		assertThat(window.to()).isEqualTo(at(LocalDate.of(2026, 12, 17), 0, 0));
		assertThat(window.contains(at(TODAY.minusDays(30), 0, 0))).isTrue();
		assertThat(window.contains(at(TODAY.minusDays(31), 23, 59))).isFalse();
		assertThat(window.contains(Instant.parse("2026-12-16T14:59:59Z"))).isTrue();
	}

}
