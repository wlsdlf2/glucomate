package com.glucomate.insight.domain;

import static com.glucomate.insight.domain.Samples.afterOnly;
import static com.glucomate.insight.domain.Samples.concat;
import static com.glucomate.insight.domain.Samples.data;
import static com.glucomate.insight.domain.Samples.paired;
import static com.glucomate.insight.domain.Samples.times;
import static com.glucomate.insight.domain.Samples.withCarbs;
import static com.glucomate.insight.domain.Samples.withCarbsG;
import static com.glucomate.insight.domain.Samples.withExercise;
import static com.glucomate.insight.domain.Samples.withMenu;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@DisplayName("식사 반응 인사이트 (I-01 ~ I-04)")
class MealResponseInsightsTest {

	final InsightEngine engine = new InsightEngine(InsightSettings.defaults());

	List<InsightResult> results(InsightData data, InsightType type) {
		return engine.calculate(data).results().stream().filter(r -> r.type() == type).toList();
	}

	@Nested
	@DisplayName("I-01 탄수화물 구간별 반응")
	class CarbBuckets {

		@ParameterizedTest(name = "{0}g → {1}")
		@CsvSource({ "0, LOW", "44, LOW", "45, MEDIUM", "74, MEDIUM", "75, HIGH", "200, HIGH" })
		@DisplayName("그램으로만 적은 식사는 45g · 75g을 기준으로 구간을 정한다")
		void gramBuckets(int grams, CarbsLevel bucket) {
			assertThat(InsightSettings.defaults().carbBucketOf(null, grams)).contains(bucket);
		}

		@Test
		@DisplayName("구간당 4건이면 만들지 않고, 두 구간이 5건씩이면 만든다")
		void minSamples() {
			var four = concat(times(4, () -> withCarbs(CarbsLevel.LOW, 20)), times(5, () -> withCarbs(CarbsLevel.HIGH, 60)));
			var five = concat(times(5, () -> withCarbs(CarbsLevel.LOW, 20)), times(5, () -> withCarbs(CarbsLevel.HIGH, 60)));

			assertThat(results(data(four), InsightType.I01)).isEmpty();
			assertThat(results(data(five), InsightType.I01)).singleElement().satisfies(r -> {
				assertThat(r.headline()).isEqualTo("지난 기록에서는 탄수화물이 많은 식사 뒤 혈당이 가장 많이 올랐어요");
				assertThat(r.sampleSize()).isEqualTo(10);
				assertThat(r.groups()).extracting(InsightGroup::key, InsightGroup::value, InsightGroup::count)
					.containsExactly(org.assertj.core.groups.Tuple.tuple("LOW", 20, 5),
							org.assertj.core.groups.Tuple.tuple("HIGH", 60, 5));
			});
		}

		@Test
		@DisplayName("식전 값이 없는 짝과 탄수 정보가 없는 식사는 빼고, 그램은 구간으로 바꿔 함께 센다")
		void mixed() {
			var meals = concat(times(3, () -> withCarbs(CarbsLevel.MEDIUM, 30)), times(2, () -> withCarbsG(50, 40)),
					times(5, () -> withCarbs(CarbsLevel.LOW, 10)), times(3, () -> afterOnly(MealKind.LUNCH, 200)),
					times(3, () -> paired(MealKind.LUNCH, 90)));

			assertThat(results(data(meals), InsightType.I01)).singleElement().satisfies(r -> {
				assertThat(r.headline()).isEqualTo("지난 기록에서는 탄수화물이 보통인 식사 뒤 혈당이 가장 많이 올랐어요");
				assertThat(r.groups()).extracting(InsightGroup::key, InsightGroup::value)
					.containsExactly(org.assertj.core.groups.Tuple.tuple("LOW", 10),
							org.assertj.core.groups.Tuple.tuple("MEDIUM", 34));
			});
		}

		@Test
		@DisplayName("한 구간만 5건이면 비교가 아니라 만들지 않는다")
		void singleGroup() {
			assertThat(results(data(times(9, () -> withCarbs(CarbsLevel.HIGH, 60))), InsightType.I01)).isEmpty();
		}

	}

	@Nested
	@DisplayName("I-02 끼니별 반응")
	class MealTypes {

		@Test
		@DisplayName("끼니당 4건이면 만들지 않고 5건이면 만든다, 간식은 빼고 평균은 반올림")
		void minSamples() {
			var base = concat(times(5, () -> paired(MealKind.BREAKFAST, 38)), times(9, () -> paired(MealKind.SNACK, 99)));
			var four = concat(base, times(4, () -> paired(MealKind.DINNER, 62)));
			var five = concat(base, times(4, () -> paired(MealKind.DINNER, 62)), List.of(paired(MealKind.DINNER, 63)));

			assertThat(results(data(four), InsightType.I02)).isEmpty();
			assertThat(results(data(five), InsightType.I02)).singleElement().satisfies(r -> {
				assertThat(r.subjectKey()).isEqualTo("MEAL_TYPE");
				assertThat(r.headline()).isEqualTo("지난 기록에서는 저녁 뒤 혈당이 가장 많이 올랐어요");
				assertThat(r.sampleSize()).isEqualTo(10);
				assertThat(r.groups()).extracting(InsightGroup::label, InsightGroup::value)
					.containsExactly(org.assertj.core.groups.Tuple.tuple("아침", 38),
							org.assertj.core.groups.Tuple.tuple("저녁", 62));
				assertThat(r.periodStart()).isEqualTo(LocalDate.of(2026, 11, 16));
				assertThat(r.periodEnd()).isEqualTo(LocalDate.of(2026, 12, 16));
			});
		}

	}

	@Nested
	@DisplayName("I-03 식후 운동 효과")
	class Exercise {

		@Test
		@DisplayName("그룹당 3건이면 만들지 않고 4건이면 만든다")
		void minSamples() {
			var three = concat(times(3, () -> withExercise(true, 30)), times(4, () -> withExercise(false, 48)));
			var four = concat(times(4, () -> withExercise(true, 30)), times(4, () -> withExercise(false, 48)));

			assertThat(results(data(three), InsightType.I03)).isEmpty();
			assertThat(results(data(four), InsightType.I03)).singleElement()
				.satisfies(r -> assertThat(r.headline()).isEqualTo("식후에 운동한 날, 2시간 뒤 혈당이 평균 18 덜 올랐어요"));
		}

		@ParameterizedTest(name = "운동함 {0} · 안 함 {1} → {2}")
		@CsvSource(delimiter = '|', value = { "60|48|식후에 운동한 날, 2시간 뒤 혈당이 평균 12 더 올랐어요",
				"40|40|식후에 운동한 날과 안 한 날, 2시간 뒤 혈당이 오른 정도가 비슷했어요" })
		@DisplayName("차이 방향에 따라 관찰한 대로 적는다")
		void wording(int withExercise, int without, String headline) {
			var meals = concat(times(4, () -> withExercise(true, withExercise)), times(4, () -> withExercise(false, without)));

			assertThat(results(data(meals), InsightType.I03)).singleElement()
				.satisfies(r -> assertThat(r.headline()).isEqualTo(headline));
		}

	}

	@Nested
	@DisplayName("I-04 자주 먹는 메뉴 반응")
	class Menus {

		@Test
		@DisplayName("메뉴당 2건이면 만들지 않고 3건이면 만든다")
		void minSamples() {
			var two = times(2, () -> withMenu(1, "제육덮밥", 70));

			assertThat(results(data(two), InsightType.I04)).isEmpty();
			assertThat(results(data(concat(two, List.of(withMenu(1, "제육덮밥", 70)))), InsightType.I04)).singleElement()
				.satisfies(r -> assertThat(r.headline()).isEqualTo("제육덮밥 먹은 뒤 혈당이 평균 70 올랐어요"));
		}

		@Test
		@DisplayName("메뉴가 여럿이면 가장 많이 오른 메뉴를 제목으로, 많이 오른 순으로")
		void several() {
			var meals = concat(times(3, () -> withMenu(1, "제육덮밥", 70)), times(4, () -> withMenu(2, "샐러드", 15)),
					times(2, () -> withMenu(3, "라면", 99)));

			assertThat(results(data(meals), InsightType.I04)).singleElement().satisfies(r -> {
				assertThat(r.headline()).isEqualTo("자주 먹는 메뉴 중 제육덮밥 뒤 혈당이 가장 많이 올랐어요");
				assertThat(r.groups()).extracting(InsightGroup::key).containsExactly("MENU:1", "MENU:2");
				assertThat(r.sampleSize()).isEqualTo(7);
			});
		}

	}

}
