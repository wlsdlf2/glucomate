package com.glucomate.reward.domain;

import static com.glucomate.reward.domain.RewardReason.FASTING_RECORDED;
import static com.glucomate.reward.domain.RewardReason.MEAL_RECORDED;
import static com.glucomate.reward.domain.RewardReason.MEDICATION_CHECKED;
import static com.glucomate.reward.domain.RewardReason.MISSION_RESULT;
import static com.glucomate.reward.domain.RewardReason.PAIR_COMPLETED;
import static com.glucomate.reward.domain.RewardReason.WEEKLY_GOAL;
import static com.glucomate.reward.domain.RewardReason.WELCOME;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

class RewardPolicyTest {

	static final Instant NOW = Instant.parse("2026-12-16T03:00:00Z");

	static final UserLimits LIMITS = new UserLimits(1, 2);

	final RewardPolicy policy = new RewardPolicy(RewardSamples.SETTINGS);

	static RewardAction action(RewardReason reason, String detail) {
		return new RewardAction(reason, detail, NOW, NOW, NOW);
	}

	static RewardAction action(RewardReason reason) {
		return action(reason, null);
	}

	static Grant grant(RewardReason reason, String detail, int amount) {
		return new Grant(reason, detail, amount);
	}

	int amount(RewardAction action, Grant... today) {
		return policy.amountFor(action, List.of(today), LIMITS);
	}

	@ParameterizedTest(name = "{0} → {1}개")
	@CsvSource({ "FASTING_RECORDED, 2", "MEAL_RECORDED, 2", "PAIR_COMPLETED, 3", "MEDICATION_CHECKED, 1",
			"EXERCISE_RECORDED, 1", "MISSION_DAY, 3", "MISSION_RESULT, 10", "WEEKLY_GOAL, 5", "WELCOME, 10" })
	@DisplayName("오늘 받은 것이 없으면 행동마다 지급 표의 별사탕을 준다")
	void baseAmounts(RewardReason reason, int expected) {
		assertThat(amount(action(reason, reason == MEAL_RECORDED ? "LUNCH" : null))).isEqualTo(expected);
	}

	@Nested
	@DisplayName("종류별 하루 상한")
	class PerKindCap {

		@Test
		@DisplayName("두 번째 공복 기록은 0개")
		void secondFasting() {
			assertThat(amount(action(FASTING_RECORDED), grant(FASTING_RECORDED, null, 2))).isZero();
		}

		@Test
		@DisplayName("같은 끼니 두 번째 식사 기록은 0개, 다른 끼니는 준다")
		void mealPerType() {
			var lunchDone = grant(MEAL_RECORDED, "LUNCH", 2);

			assertThat(amount(action(MEAL_RECORDED, "LUNCH"), lunchDone)).isZero();
			assertThat(amount(action(MEAL_RECORDED, "DINNER"), lunchDone)).isEqualTo(2);
		}

		@Test
		@DisplayName("간식 식사 기록은 0개")
		void snack() {
			assertThat(amount(action(MEAL_RECORDED, "SNACK"))).isZero();
		}

		@ParameterizedTest(name = "대상 끼니 {0}개 · 이미 {1}번 → {2}개")
		@CsvSource({ "1, 0, 3", "1, 1, 0", "3, 2, 3", "3, 3, 0" })
		@DisplayName("짝 완성은 측정 빈도 맞춤의 대상 끼니 수까지 ('하루 1~2회' 사용자는 1끼니분만)")
		void pairUpToTargetMeals(int pairMeals, int already, int expected) {
			var today = new ArrayList<Grant>();
			for (int i = 0; i < already; i++) {
				today.add(grant(PAIR_COMPLETED, null, 3));
			}

			int amount = policy.amountFor(action(PAIR_COMPLETED), today, new UserLimits(pairMeals, 0));

			assertThat(amount).isEqualTo(expected);
		}

		@Test
		@DisplayName("복약 체크는 복약 시점 수까지 ('못 먹었어요'도 같은 체크)")
		void medicationUpToTimes() {
			var one = grant(MEDICATION_CHECKED, null, 1);

			assertThat(amount(action(MEDICATION_CHECKED), one)).isEqualTo(1);
			assertThat(amount(action(MEDICATION_CHECKED), one, one)).isZero();
		}

		@ParameterizedTest
		@EnumSource(value = RewardReason.class, names = { "EXERCISE_RECORDED", "MISSION_DAY" })
		@DisplayName("운동 기록 · 실험 하루 수행은 하루 1회")
		void oncePerDay(RewardReason reason) {
			assertThat(amount(action(reason), grant(reason, null, 1))).isZero();
		}

		@Test
		@DisplayName("끼니가 없는 지난 식사 이력이 있어도 계산이 실패하지 않는다")
		void mealWithoutDetail() {
			assertThat(amount(action(MEAL_RECORDED, "LUNCH"), grant(MEAL_RECORDED, null, 2))).isEqualTo(2);
		}

		@Test
		@DisplayName("0개로 끝난 이력(몰아 적기 등)은 종류별 상한에 세지 않는다")
		void zeroGrantsDoNotCount() {
			assertThat(amount(action(FASTING_RECORDED), grant(FASTING_RECORDED, null, 0))).isEqualTo(2);
		}

	}

	@Nested
	@DisplayName("하루 총 상한 15개")
	class DailyCap {

		@ParameterizedTest(name = "오늘 {0}개 받음 → 공복 +2 중 {1}개")
		@CsvSource({ "13, 2", "14, 1", "15, 0" })
		@DisplayName("남은 만큼만 준다")
		void remainingOnly(int earned, int expected) {
			assertThat(amount(action(FASTING_RECORDED), filler(earned))).isEqualTo(expected);
		}

		@ParameterizedTest
		@EnumSource(value = RewardReason.class, names = { "MISSION_RESULT", "WEEKLY_GOAL", "WELCOME" })
		@DisplayName("실험 결과 · 주간 목표 · 시작 선물은 상한 밖이라 15개를 받았어도 다 준다")
		void outsideCap(RewardReason reason) {
			assertThat(amount(action(reason), filler(15))).isEqualTo(RewardSamples.SETTINGS.baseAmount(reason));
		}

		@Test
		@DisplayName("상한 밖 지급은 하루 총 상한에 세지 않는다")
		void outsideCapNotCounted() {
			var today = new Grant[] { grant(WELCOME, null, 10), grant(MISSION_RESULT, null, 10),
					grant(WEEKLY_GOAL, null, 5) };

			assertThat(amount(action(FASTING_RECORDED), today)).isEqualTo(2);
		}

		/** 상한 안 지급(식사 기록)으로 n개를 채운 오늘 이력 */
		private Grant[] filler(int n) {
			var grants = new ArrayList<Grant>();
			int left = n;
			for (int i = 0; left > 0; i++) {
				int one = Math.min(left, 2);
				grants.add(grant(MEAL_RECORDED, "MEAL" + i, one));
				left -= one;
			}
			return grants.toArray(Grant[]::new);
		}

	}

	@Nested
	@DisplayName("몰아 적기 · 기기 시계")
	class Backfill {

		@ParameterizedTest(name = "측정 시각이 입력 시각보다 {0}분 이름 → {1}개")
		@CsvSource({ "1439, 2", "1440, 2", "1441, 0" })
		@DisplayName("측정 · 식사 시각이 기기 입력 시각보다 24시간 넘게 이르면 보상 없음 (23시간 59분 지급 · 24시간 1분 없음)")
		void backfillCutoff(long minutesEarlier, int expected) {
			var action = new RewardAction(FASTING_RECORDED, null, NOW.minus(Duration.ofMinutes(minutesEarlier)), NOW,
					NOW);

			assertThat(amount(action)).isEqualTo(expected);
		}

		@ParameterizedTest(name = "입력 시각이 수신 시각보다 {0}초 이름 → {1}개")
		@CsvSource({ "604800, 2", "604801, 0" })
		@DisplayName("기기 입력 시각이 서버 수신 시각보다 7일 넘게 이르면 보상 없음 (기기 시계 조작 방지)")
		void clockSkew(long secondsEarlier, int expected) {
			var recordedAt = NOW.minusSeconds(secondsEarlier);
			var action = new RewardAction(FASTING_RECORDED, null, recordedAt, recordedAt, NOW);

			assertThat(amount(action)).isEqualTo(expected);
		}

	}

	@Test
	@DisplayName("행동 시각이 서버가 받은 시각보다 늦으면(미래) 받은 시각을 행동 시각으로 본다 (내일 몫을 미리 받지 않게)")
	void futureActionUsesReceivedAt() {
		var tomorrow = NOW.plus(Duration.ofDays(1));

		assertThat(new RewardAction(FASTING_RECORDED, null, tomorrow, NOW, NOW).effectiveAt()).isEqualTo(NOW);
		assertThat(new RewardAction(FASTING_RECORDED, null, NOW.minusSeconds(60), NOW, NOW).effectiveAt())
			.isEqualTo(NOW.minusSeconds(60));
	}

	@Test
	@DisplayName("보상 입력에는 혈당 수치가 없다 (수치에 따라 보상이 달라질 수 없게)")
	void noGlucoseValueInInput() {
		var names = Arrays.stream(RewardAction.class.getRecordComponents()).map(c -> c.getName().toLowerCase()).toList();

		assertThat(names).noneMatch(n -> n.contains("value") || n.contains("mgdl") || n.contains("glucose"));
	}

	@ParameterizedTest(name = "모든 끼니 대상 {0} → {1}끼니")
	@CsvSource({ "false, 1", "true, 3" })
	@DisplayName("짝 완성 대상 끼니 수: 고른 끼니 1개, 모든 끼니면 아침 · 점심 · 저녁 3개 (측정 빈도 맞춤 표, 간식 제외)")
	void pairMeals(boolean everyMeal, int expected) {
		assertThat(UserLimits.pairMealsFor(everyMeal)).isEqualTo(expected);
	}

	@Test
	@DisplayName("설정값이 0 이하면 시작하지 않는다")
	void invalidSettings() {
		assertThatThrownBy(() -> RewardSamples.settingsWithDailyCap(0)).isInstanceOf(IllegalArgumentException.class)
			.hasMessageContaining("glucomate.reward.daily-cap");
	}

}
