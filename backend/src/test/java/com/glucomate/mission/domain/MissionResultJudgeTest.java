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
import java.time.Instant;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.glucomate.mission.domain.MissionSamples.Records;

class MissionResultJudgeTest {

	final MissionJudge judge = new MissionJudge(SETTINGS);

	final MissionResultJudge resultJudge = new MissionResultJudge(SETTINGS);

	static final ActiveMission DINNER_CARBS = mission(5, target(MissionTemplate.M01, MealKind.DINNER),
			CarbsLevel.HIGH);

	MissionResult result(ActiveMission mission, Records records) {
		var built = records.build();
		return resultJudge.judge(mission, judge.progress(mission, built, SEOUL), built, SEOUL);
	}

	/** 기준선 기간(시작 전)에 대상 끼니 짝을 rises만큼 넣는다 */
	static Records baselineDinners(Records records, int... rises) {
		for (int i = 0; i < rises.length; i++) {
			var meal = records.meal(MealKind.DINNER, day(-i, 19, 0), CarbsLevel.HIGH, null, null);
			records.pair(meal, 100, 100 + rises[i]);
		}
		return records;
	}

	/** 실험 기간에 이 실험에 넣은 저녁 짝을 rises만큼 넣는다 */
	static Records missionDinners(Records records, int... rises) {
		for (int i = 0; i < rises.length; i++) {
			var meal = records.meal(MealKind.DINNER, day(i + 1, 19, 0), CarbsLevel.MEDIUM, null, 5L);
			records.pair(meal, 100, 100 + rises[i]);
		}
		return records;
	}

	@Nested
	@DisplayName("상승폭 기준선")
	class RiseBaseline {

		@Test
		@DisplayName("시작 전 30일 대상 끼니의 식전 · 식후가 모두 있는 짝만 평균 낸다")
		void targetMealPairsOnly() {
			var records = baselineDinners(new Records(), 60, 64);
			var noBefore = records.meal(MealKind.DINNER, day(-5, 19, 0));
			records.afterOnly(noBefore, 250);
			var lunch = records.meal(MealKind.LUNCH, day(-5, 12, 0));
			records.pair(lunch, 100, 200);

			var baseline = resultJudge.baseline(DINNER_CARBS.target(), records.build(), STARTS_AT);

			assertThat(baseline).isEqualTo(new Stat(62, 2));
		}

		@ParameterizedTest(name = "시작 {0}분 전 → 기준선 {1}건")
		@CsvSource({ "0, 0", "1, 1", "43200, 1", "43201, 0" })
		@DisplayName("시작 시각 전부터 30일 전까지(포함)만 기준선, 시작 시각의 식사는 들어가지 않는다")
		void windowBoundary(long minutesBefore, int count) {
			var records = new Records();
			var meal = records.meal(MealKind.DINNER, STARTS_AT.minus(Duration.ofMinutes(minutesBefore)));
			records.pair(meal, 100, 160);

			assertThat(resultJudge.baseline(DINNER_CARBS.target(), records.build(), STARTS_AT).count())
				.isEqualTo(count);
		}

		@Test
		@DisplayName("기준선은 저혈당 기준 미만 값도 그대로 쓴다 (빼는 것은 결과 표본만: '성공으로 판정하지 않음')")
		void baselineKeepsLowValues() {
			var records = new Records();
			var low = records.meal(MealKind.DINNER, day(-1, 19, 0));
			records.pair(low, 60, 65);

			assertThat(resultJudge.baseline(DINNER_CARBS.target(), records.build(), STARTS_AT))
				.isEqualTo(new Stat(5, 1));
		}

		@Test
		@DisplayName("메뉴 실험(M-03)의 기준선은 대상 메뉴를 먹은 식사")
		void menuBaseline() {
			var records = new Records();
			var target = records.meal(MealKind.LUNCH, day(-1, 12, 0), null, 7L, null);
			records.pair(target, 100, 175);
			var other = records.meal(MealKind.LUNCH, day(-2, 12, 0), null, 3L, null);
			records.pair(other, 100, 140);

			var baseline = resultJudge.baseline(new MissionTarget(MissionTemplate.M03, null, "MENU:7", "짜장면", null),
					records.build(), STARTS_AT);

			assertThat(baseline).isEqualTo(new Stat(75, 1));
		}

		@Test
		@DisplayName("끼니 구분이 없으면 간식을 뺀 모든 끼니")
		void anyMainMeal() {
			var records = new Records();
			records.pair(records.meal(MealKind.BREAKFAST, day(-1, 8, 0)), 100, 140);
			records.pair(records.meal(MealKind.LUNCH, day(-1, 12, 0)), 100, 160);
			records.pair(records.meal(MealKind.SNACK, day(-1, 15, 0)), 100, 200);

			assertThat(resultJudge.baseline(target(MissionTemplate.M02, null), records.build(), STARTS_AT))
				.isEqualTo(new Stat(50, 2));
		}

	}

	@Nested
	@DisplayName("판정")
	class Verdicts {

		@Test
		@DisplayName("결과는 수행한 식사의 상승폭 평균, 평소보다 10 이상 덜 오르면 IMPROVED")
		void improved() {
			var records = missionDinners(baselineDinners(new Records(), 60, 62, 64), 40, 41, 42);

			var result = result(DINNER_CARBS, records);

			assertThat(result.verdict()).isEqualTo(Verdict.IMPROVED);
			assertThat(result.baseline()).isEqualTo(new Stat(62, 3));
			assertThat(result.result()).isEqualTo(new Stat(41, 3));
			assertThat(result.message()).isEqualTo("탄수화물을 줄인 날, 평소보다 평균 21 덜 올랐어요");
		}

		@ParameterizedTest(name = "결과 {0}건 · 기준선 {1}건 → {2}")
		@CsvSource({ "2, 3, NOT_ENOUGH_DATA", "3, 2, NOT_ENOUGH_DATA", "3, 3, IMPROVED" })
		@DisplayName("결과나 기준선이 3건 미만이면 NOT_ENOUGH_DATA")
		void minSamples(int resultCount, int baselineCount, Verdict expected) {
			var records = new Records();
			baselineDinners(records, java.util.stream.IntStream.range(0, baselineCount).map(i -> 60).toArray());
			missionDinners(records, java.util.stream.IntStream.range(0, resultCount).map(i -> 30).toArray());

			var result = result(DINNER_CARBS, records);

			assertThat(result.verdict()).isEqualTo(expected);
			if (expected == Verdict.NOT_ENOUGH_DATA) {
				assertThat(result.message()).isEqualTo("아직 차이를 말하기 어려워요");
			}
		}

		@ParameterizedTest(name = "평소 60 · 실험 {0} → {1}")
		@CsvSource({ "51, NO_CLEAR_DIFFERENCE", "50, IMPROVED", "69, NO_CLEAR_DIFFERENCE", "70, HIGHER" })
		@DisplayName("차이가 10 미만이면 NO_CLEAR_DIFFERENCE, 실험 때 더 오르면 HIGHER")
		void minDiff(int missionRise, Verdict expected) {
			var records = missionDinners(baselineDinners(new Records(), 60, 60, 60), missionRise, missionRise,
					missionRise);

			assertThat(result(DINNER_CARBS, records).verdict()).isEqualTo(expected);
		}

		@Test
		@DisplayName("더 올랐거나 차이가 작으면 관찰대로 말한다")
		void otherMessages() {
			var higher = missionDinners(baselineDinners(new Records(), 60, 60, 60), 75, 75, 75);
			var similar = missionDinners(baselineDinners(new Records(), 60, 60, 60), 58, 58, 58);

			assertThat(result(DINNER_CARBS, higher).message()).isEqualTo("탄수화물을 줄인 날, 평소보다 평균 15 더 올랐어요");
			assertThat(result(DINNER_CARBS, similar).message()).isEqualTo("탄수화물을 줄인 날, 평소와 큰 차이는 없었어요");
		}

		@ParameterizedTest(name = "식후 {0} → 결과 {1}건")
		@CsvSource({ "69, 2", "70, 3" })
		@DisplayName("결과 표본에서 식후 값이 저혈당 기준(70) 미만인 식사는 뺀다")
		void lowExcluded(int afterValue, int count) {
			var records = missionDinners(baselineDinners(new Records(), 60, 60, 60), 40, 40);
			var low = records.meal(MealKind.DINNER, day(4, 19, 0), CarbsLevel.LOW, null, 5L);
			records.pair(low, afterValue - 10, afterValue);

			assertThat(result(DINNER_CARBS, records).result().count()).isEqualTo(count);
		}

		@Test
		@DisplayName("식전 값이 없는 짝은 결과에 쓰지 않는다")
		void resultNeedsRise() {
			var records = missionDinners(baselineDinners(new Records(), 60, 60, 60), 40, 40);
			var afterOnly = records.meal(MealKind.DINNER, day(5, 19, 0), CarbsLevel.LOW, null, 5L);
			records.afterOnly(afterOnly, 130);

			var result = result(DINNER_CARBS, records);

			assertThat(result.performedDays()).isEqualTo(3);
			assertThat(result.result().count()).isEqualTo(2);
		}

	}

	@Nested
	@DisplayName("공복 실험 (M-07)")
	class Fasting {

		static final ActiveMission EARLY_DINNER = mission(3,
				new MissionTarget(MissionTemplate.M07, MealKind.DINNER, "DINNER_TIME", null, null));

		@Test
		@DisplayName("기준선은 시작 전 30일 공복 평균, 결과는 수행한 저녁 다음 날 공복 평균")
		void nextDayFasting() {
			var records = new Records().fasting(START_DATE.minusDays(1), 7, 130)
				.fasting(START_DATE.minusDays(2), 7, 126)
				.fasting(START_DATE.minusDays(3), 7, 128);
			for (int d = 1; d <= 3; d++) {
				records.meal(MealKind.DINNER, day(d, 18, 30), null, null, 3L);
				records.fasting(START_DATE.plusDays(d), 7, 110 + d);
			}
			records.fasting(START_DATE.plusDays(5), 7, 90); // 전날 실험한 저녁이 없음

			var result = result(EARLY_DINNER, records);

			assertThat(result.baseline()).isEqualTo(new Stat(128, 3));
			assertThat(result.result()).isEqualTo(new Stat(112, 3));
			assertThat(result.verdict()).isEqualTo(Verdict.IMPROVED);
			assertThat(result.message()).isEqualTo("저녁을 일찍 끝낸 다음 날, 공복 혈당이 평소보다 평균 16 낮았어요");
		}

		@Test
		@DisplayName("다음 날 공복 값이 저혈당 기준 미만이면 결과에서 뺀다")
		void lowFastingExcluded() {
			var records = new Records();
			records.meal(MealKind.DINNER, day(1, 18, 30), null, null, 3L);
			records.fasting(START_DATE.plusDays(1), 7, 65);

			assertThat(result(EARLY_DINNER, records).result().count()).isZero();
		}

	}

	@Nested
	@DisplayName("기록 습관 실험")
	class Habit {

		@Test
		@DisplayName("M-04 · M-05 · M-06은 비교 없이 HABIT, 수행한 날 수를 말한다")
		void habit() {
			var records = new Records().fasting(START_DATE.plusDays(1), 7, 110)
				.fasting(START_DATE.plusDays(2), 7, 110);

			var result = result(mission(1, target(MissionTemplate.M06, null)), records);

			assertThat(result.verdict()).isEqualTo(Verdict.HABIT);
			assertThat(result.baseline()).isNull();
			assertThat(result.result()).isNull();
			assertThat(result.performedDays()).isEqualTo(2);
			assertThat(result.message()).isEqualTo("일어나서 공복 혈당을 2번 쟀어요");
		}

		@Test
		@DisplayName("기록 습관 실험의 기준선은 없다")
		void noBaseline() {
			assertThat(resultJudge.baseline(target(MissionTemplate.M04, null), new Records().build(), Instant.EPOCH))
				.isNull();
		}

	}

}
