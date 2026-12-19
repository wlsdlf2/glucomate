package com.glucomate.mission.domain;

import static com.glucomate.mission.domain.MissionSamples.SETTINGS;
import static com.glucomate.mission.domain.MissionSamples.target;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import com.glucomate.mission.domain.InsightCandidate.Group;
import com.glucomate.user.MeasureFrequency;

class MissionSuggesterTest {

	static final Map<String, HourRange> SLOTS = Map.of("DAWN", new HourRange(0, 6), "MORNING", new HourRange(6, 12),
			"AFTERNOON", new HourRange(12, 18), "EVENING", new HourRange(18, 24));

	final MissionSuggester suggester = new MissionSuggester(SETTINGS);

	static InsightCandidate mealTypes(long id, int breakfast, int lunch, int dinner) {
		return new InsightCandidate(id, "I-02", "MEAL_TYPE", "지난 기록에서는 저녁 뒤 혈당이 가장 많이 올랐어요",
				List.of(new Group("BREAKFAST", "아침", breakfast, 5), new Group("LUNCH", "점심", lunch, 5),
						new Group("DINNER", "저녁", dinner, 5)));
	}

	static InsightCandidate carbs(long id, int low, int high) {
		return new InsightCandidate(id, "I-01", "CARBS", "탄수",
				List.of(new Group("LOW", "적게", low, 5), new Group("HIGH", "많이", high, 5)));
	}

	static InsightCandidate exercise(long id, int with, int without) {
		return new InsightCandidate(id, "I-03", "EXERCISE", "운동", List.of(new Group("WITH_EXERCISE", "운동함", with, 4),
				new Group("WITHOUT_EXERCISE", "운동 안 함", without, 4)));
	}

	static InsightCandidate menus(long id, Group... groups) {
		return new InsightCandidate(id, "I-04", "MENU", "메뉴", List.of(groups));
	}

	static InsightCandidate slots(long id, int dawn, int afternoon) {
		return new InsightCandidate(id, "I-05", "TIME_SLOT", "시간대",
				List.of(new Group("DAWN", "새벽", dawn, 5), new Group("AFTERNOON", "오후", afternoon, 15)));
	}

	static InsightCandidate dinnerTime(long id, int before, int after) {
		return new InsightCandidate(id, "I-07", "DINNER_TIME", "저녁 시각",
				List.of(new Group("BEFORE_CUTOFF", "20시 전", before, 4), new Group("AFTER_CUTOFF", "20시 이후", after, 4)));
	}

	static InsightCandidate dinnerCarbs(long id, int high, int lowMedium) {
		return new InsightCandidate(id, "I-07", "DINNER_CARBS", "저녁 탄수",
				List.of(new Group("CARBS_HIGH", "많이", high, 4), new Group("CARBS_LOW_MEDIUM", "적게 · 보통", lowMedium, 4)));
	}

	static InsightCandidate fastingTrend(long id) {
		return new InsightCandidate(id, "I-06", "FASTING_TREND", "공복 추이",
				List.of(new Group("RECENT", "최근 7일", 110, 5), new Group("PREVIOUS", "그 전 7일", 120, 5)));
	}

	List<MissionPlan> suggest(List<InsightCandidate> insights, MeasureFrequency frequency, List<MissionTarget> inProgress,
			List<MissionTarget> suggestedToday) {
		return suggester.suggest(new SuggestionContext(insights, frequency, inProgress, suggestedToday, SLOTS));
	}

	List<MissionPlan> suggest(InsightCandidate... insights) {
		return suggest(List.of(insights), MeasureFrequency.DAILY_1_2, List.of(), List.of());
	}

	static List<MissionTemplate> templates(List<MissionPlan> plans) {
		return plans.stream().map(p -> p.target().template()).toList();
	}

	@Nested
	@DisplayName("인사이트가 없을 때")
	class WithoutInsight {

		@ParameterizedTest(name = "{0} → M-06 먼저")
		@EnumSource(value = MeasureFrequency.class, names = { "LESS_THAN_DAILY", "DAILY_1_2" })
		@DisplayName("하루 1~2회 이하로 재는 사용자에게는 공복 재기(M-06) · 식후 2시간 재기(M-04) 순으로 제안한다")
		void fastingFirst(MeasureFrequency frequency) {
			var plans = suggest(List.of(), frequency, List.of(), List.of());

			assertThat(templates(plans)).containsExactly(MissionTemplate.M06, MissionTemplate.M04);
		}

		@ParameterizedTest(name = "{0} → M-04 먼저")
		@EnumSource(value = MeasureFrequency.class, names = { "DAILY_3_PLUS", "CGM" })
		@DisplayName("하루 3회 이상 · CGM 사용자에게는 식후 2시간 재기(M-04)를 먼저 제안한다")
		void postMealFirst(MeasureFrequency frequency) {
			var plans = suggest(List.of(), frequency, List.of(), List.of());

			assertThat(templates(plans)).containsExactly(MissionTemplate.M04, MissionTemplate.M06);
		}

		@Test
		@DisplayName("기록 습관 실험은 근거 인사이트가 없고 끼니 구분도 없다")
		void habitTargets() {
			var plans = suggest();

			assertThat(plans).allSatisfy(plan -> {
				assertThat(plan.insightId()).isNull();
				assertThat(plan.target().mealType()).isNull();
			});
		}

	}

	@Nested
	@DisplayName("인사이트 → 템플릿")
	class InsightToTemplate {

		@Test
		@DisplayName("끼니별 반응(I-02)은 가장 많이 오른 끼니의 탄수 줄이기(M-01)가 된다")
		void mealTypeToM01() {
			var plan = suggest(mealTypes(11, 40, 50, 62)).getFirst();

			assertThat(plan.target()).isEqualTo(target(MissionTemplate.M01, MealKind.DINNER));
			assertThat(plan.insightId()).isEqualTo(11);
			assertThat(plan.reason()).isEqualTo("지난 기록에서는 저녁 뒤 혈당이 가장 많이 올랐어요");
		}

		@Test
		@DisplayName("탄수 구간(I-01)은 끼니 구분 없는 M-01, 끼니별 반응에서 M-01이 나오면 생략한다")
		void carbsToM01() {
			assertThat(suggest(carbs(12, 30, 70)).getFirst().target()).isEqualTo(target(MissionTemplate.M01, null));

			var both = suggest(carbs(12, 30, 90), mealTypes(11, 40, 50, 62));
			assertThat(templates(both)).containsOnlyOnce(MissionTemplate.M01);
			assertThat(both.getFirst().target().mealType()).isEqualTo(MealKind.DINNER);
		}

		@Test
		@DisplayName("식후 운동(I-03)은 식후 걷기(M-02), 끼니 구분 없음")
		void exerciseToM02() {
			assertThat(suggest(exercise(13, 35, 55)).getFirst().target()).isEqualTo(target(MissionTemplate.M02, null));
		}

		@Test
		@DisplayName("자주 먹는 메뉴(I-04)는 가장 많이 오른 메뉴 대신 다른 메뉴 먹기(M-03), 대상 메뉴의 키와 이름을 담는다")
		void menuToM03() {
			var plan = suggest(menus(14, new Group("MENU:3", "김치찌개", 48, 3), new Group("MENU:7", "짜장면", 75, 3)))
				.getFirst();

			assertThat(plan.target()).isEqualTo(new MissionTarget(MissionTemplate.M03, null, "MENU:7", "짜장면", null));
			assertThat(plan.target().menuId()).isEqualTo(7L);
		}

		@Test
		@DisplayName("범위 밖 시간대(I-05)는 비율이 가장 높은 시간대에 재기(M-05), 시간 범위를 담는다")
		void slotToM05() {
			var plan = suggest(slots(15, 20, 40)).getFirst();

			assertThat(plan.target())
				.isEqualTo(new MissionTarget(MissionTemplate.M05, null, "AFTERNOON", "오후", new HourRange(12, 18)));
		}

		@Test
		@DisplayName("전날 저녁과 다음 날 공복(I-07)은 저녁 시각 · 저녁 탄수 각각 M-07이 된다")
		void dinnerToM07() {
			var plans = suggest(dinnerTime(16, 110, 125), dinnerCarbs(17, 128, 112));

			assertThat(plans.subList(0, 2)).extracting(MissionPlan::target)
				.containsExactlyInAnyOrder(new MissionTarget(MissionTemplate.M07, MealKind.DINNER, "DINNER_TIME", null, null),
						new MissionTarget(MissionTemplate.M07, MealKind.DINNER, "DINNER_CARBS", null, null));
		}

		@Test
		@DisplayName("공복 추이(I-06)는 연결 템플릿이 없어 기록 습관 실험만 나온다")
		void fastingTrendHasNoTemplate() {
			assertThat(templates(suggest(fastingTrend(18)))).containsExactly(MissionTemplate.M06, MissionTemplate.M04);
		}

	}

	@Nested
	@DisplayName("영향도 순서")
	class Ordering {

		@Test
		@DisplayName("가장 높은 그룹과 가장 낮은 그룹의 차이가 큰 인사이트부터, 기록 습관 실험은 남는 자리에 채운다")
		void byImpact() {
			// 끼니 차이 22, 운동 차이 30, 저녁 시각 차이 15
			var plans = suggest(mealTypes(11, 40, 50, 62), exercise(13, 35, 65), dinnerTime(16, 110, 125));

			assertThat(templates(plans)).containsExactly(MissionTemplate.M02, MissionTemplate.M01, MissionTemplate.M07);
		}

		@Test
		@DisplayName("비율(%)인 범위 밖 시간대(I-05)는 차이가 커도 mg/dL 인사이트 뒤에 온다")
		void ratioAfterMgDl() {
			var plans = suggest(slots(15, 0, 90), exercise(13, 50, 52));

			assertThat(templates(plans)).containsExactly(MissionTemplate.M02, MissionTemplate.M05, MissionTemplate.M06);
		}

		@Test
		@DisplayName("그룹이 하나뿐인 인사이트는 영향도 0")
		void singleGroupImpactZero() {
			var plans = suggest(menus(14, new Group("MENU:3", "김치찌개", 80, 3)), exercise(13, 50, 51));

			assertThat(templates(plans)).containsExactly(MissionTemplate.M02, MissionTemplate.M03, MissionTemplate.M06);
		}

	}

	@Nested
	@DisplayName("하루 제안 · 동시 진행 상한")
	class Limits {

		@Test
		@DisplayName("하루 제안은 3개까지, 4번째는 만들지 않는다")
		void maxPerDay() {
			var plans = suggest(mealTypes(11, 40, 50, 62), exercise(13, 35, 65), dinnerTime(16, 110, 125),
					slots(15, 0, 90));

			assertThat(plans).hasSize(3);
		}

		@ParameterizedTest(name = "오늘 이미 {0}개 → {1}개 더")
		@CsvSource({ "0, 3", "1, 2", "2, 1", "3, 0" })
		@DisplayName("오늘 이미 만든 제안을 빼고 남은 만큼만 만든다")
		void remainingToday(int already, int expected) {
			var suggested = new ArrayList<MissionTarget>();
			for (int i = 0; i < already; i++) {
				suggested.add(new MissionTarget(MissionTemplate.M03, null, "MENU:" + (100 + i), "메뉴", null));
			}
			var plans = suggest(List.of(mealTypes(11, 40, 50, 62), exercise(13, 35, 65), dinnerTime(16, 110, 125)),
					MeasureFrequency.DAILY_1_2, List.of(), suggested);

			assertThat(plans).hasSize(expected);
		}

		@Test
		@DisplayName("오늘 이미 제안했거나 진행 중인 것(같은 템플릿 · 끼니 · 대상)은 다시 제안하지 않는다")
		void noDuplicates() {
			var plans = suggest(List.of(mealTypes(11, 40, 50, 62), exercise(13, 35, 65)), MeasureFrequency.DAILY_1_2,
					List.of(target(MissionTemplate.M02, null)), List.of(target(MissionTemplate.M01, MealKind.DINNER)));

			assertThat(templates(plans)).containsExactly(MissionTemplate.M06, MissionTemplate.M04);
		}

		@Test
		@DisplayName("다른 끼니의 같은 템플릿은 다른 실험이다")
		void otherMealIsDifferent() {
			var plans = suggest(List.of(mealTypes(11, 40, 50, 62)), MeasureFrequency.DAILY_1_2, List.of(),
					List.of(target(MissionTemplate.M01, MealKind.LUNCH)));

			assertThat(plans.getFirst().target()).isEqualTo(target(MissionTemplate.M01, MealKind.DINNER));
		}

		@ParameterizedTest(name = "진행 중 {0}개 → 제안 {1}")
		@CsvSource({ "1, true", "2, false" })
		@DisplayName("진행 중인 실험이 2개면 제안하지 않는다")
		void concurrent(int inProgress, boolean expected) {
			var running = new ArrayList<MissionTarget>();
			for (int i = 0; i < inProgress; i++) {
				running.add(new MissionTarget(MissionTemplate.M03, null, "MENU:" + (100 + i), "메뉴", null));
			}

			var plans = suggest(List.of(), MeasureFrequency.DAILY_1_2, running, List.of());

			assertThat(plans.isEmpty()).isNotEqualTo(expected);
		}

	}

	@Nested
	@DisplayName("목표 횟수")
	class TargetCount {

		@ParameterizedTest(name = "{0}")
		@EnumSource(MeasureFrequency.class)
		@DisplayName("행동 실험(M-01 · M-02 · M-03)은 측정 빈도와 무관하게 3번")
		void actionMissions(MeasureFrequency frequency) {
			var plans = suggest(List.of(mealTypes(11, 40, 50, 62), exercise(13, 35, 65),
					menus(14, new Group("MENU:3", "김치찌개", 48, 3))), frequency, List.of(), List.of());

			assertThat(plans).extracting(MissionPlan::targetCount).containsOnly(3);
		}

		@ParameterizedTest(name = "{0} → {1}번")
		@CsvSource({ "LESS_THAN_DAILY, 2", "DAILY_1_2, 3", "DAILY_3_PLUS, 3", "CGM, 3" })
		@DisplayName("측정 실험(M-04 · M-05 · M-06 · M-07)은 측정 빈도 '하루 1회 미만'이면 2번으로 낮춘다")
		void measuringMissions(MeasureFrequency frequency, int expected) {
			var plans = suggest(List.of(slots(15, 0, 90), dinnerTime(16, 110, 125)), frequency, List.of(), List.of());

			assertThat(templates(plans)).containsExactlyInAnyOrder(MissionTemplate.M07, MissionTemplate.M05,
					frequency.everyMeal() ? MissionTemplate.M04 : MissionTemplate.M06);
			assertThat(plans).extracting(MissionPlan::targetCount).containsOnly(expected);
		}

	}

}
