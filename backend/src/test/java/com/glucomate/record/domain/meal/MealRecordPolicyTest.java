package com.glucomate.record.domain.meal;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

@DisplayName("식사 기록 입력 규칙")
class MealRecordPolicyTest {

	/** 메뉴 100자 · 탄수화물 0~500g (가정값), 미래 시각은 서버 시각 + 5분까지 */
	final MealRecordPolicy policy = new MealRecordPolicy(new MealLimits(100, 500, Duration.ofMinutes(5)));

	static final Instant NOW = Instant.parse("2026-12-14T11:00:00Z");

	static final Instant PAST = NOW.minus(Duration.ofHours(1));

	@Nested
	@DisplayName("메뉴 (100자, 비워도 됨)")
	class Menu {

		@Test
		@DisplayName("100자는 저장할 수 있다")
		void at100() {
			assertThat(policy.violations(meal(PAST, "가".repeat(100), null, null, null), NOW)).isEmpty();
		}

		@Test
		@DisplayName("101자는 메뉴 길이 위반")
		void at101() {
			assertThat(policy.violations(meal(PAST, "가".repeat(101), null, null, null), NOW))
				.containsExactly(new MealViolation("menuText", MealRule.MENU_TOO_LONG));
		}

		@Test
		@DisplayName("이모지 100개는 100자로 센다 (저장할 수 있다)")
		void emojiCountsAsOneCharacter() {
			assertThat(policy.violations(meal(PAST, "🍜".repeat(100), null, null, null), NOW)).isEmpty();
		}

		@Test
		@DisplayName("메뉴 없이 끼니와 탄수화물 레벨만 보내도 저장할 수 있다 (알림 버튼에서 기록)")
		void noMenuFromNotification() {
			var input = new MealInput(MealType.LUNCH, PAST, null, null, CarbsLevel.MEDIUM, MealSource.NOTIFICATION,
					null);
			assertThat(policy.violations(input, NOW)).isEmpty();
		}

	}

	@Nested
	@DisplayName("탄수화물 (g 0~500 또는 레벨, 둘 중 하나만)")
	class Carbs {

		@ParameterizedTest(quoteTextArguments = false, name = "{0}g은 저장할 수 있다")
		@ValueSource(ints = { 0, 500 })
		void gramsAccepted(int grams) {
			assertThat(policy.violations(meal(PAST, null, grams, null, null), NOW)).isEmpty();
		}

		@ParameterizedTest(quoteTextArguments = false, name = "{0}g은 탄수화물 범위 위반")
		@ValueSource(ints = { -1, 501 })
		void gramsRejected(int grams) {
			assertThat(policy.violations(meal(PAST, null, grams, null, null), NOW))
				.containsExactly(new MealViolation("carbsG", MealRule.CARBS_OUT_OF_RANGE));
		}

		@ParameterizedTest(quoteTextArguments = false, name = "레벨 {0}만 보내면 저장할 수 있다")
		@EnumSource(CarbsLevel.class)
		void levelOnly(CarbsLevel level) {
			assertThat(policy.violations(meal(PAST, null, null, level, null), NOW)).isEmpty();
		}

		@Test
		@DisplayName("g와 레벨을 둘 다 비워도 저장할 수 있다")
		void neither() {
			assertThat(policy.violations(meal(PAST, "김밥", null, null, null), NOW)).isEmpty();
		}

		@Test
		@DisplayName("g와 레벨을 함께 보내면 위반")
		void both() {
			assertThat(policy.violations(meal(PAST, null, 60, CarbsLevel.HIGH, null), NOW))
				.containsExactly(new MealViolation("carbsG", MealRule.CARBS_BOTH_GIVEN));
		}

	}

	@Nested
	@DisplayName("미래 시각 (서버 시각 + 5분까지)")
	class Future {

		@Test
		@DisplayName("식사 시각이 서버 시각 + 5분이면 저장할 수 있다 (기기 시계 오차)")
		void eatenAtTolerance() {
			assertThat(policy.violations(meal(NOW.plus(Duration.ofMinutes(5)), null, null, null, null), NOW))
				.isEmpty();
		}

		@Test
		@DisplayName("식사 시각이 서버 시각 + 5분 1초이면 미래 시각 위반")
		void eatenAtBeyondTolerance() {
			assertThat(policy.violations(meal(NOW.plusSeconds(301), null, null, null, null), NOW))
				.containsExactly(new MealViolation("eatenAt", MealRule.IN_FUTURE));
		}

		@Test
		@DisplayName("기기 입력 시각이 서버 시각 + 5분 1초이면 미래 시각 위반")
		void recordedAtBeyondTolerance() {
			assertThat(policy.violations(meal(PAST, null, null, null, NOW.plusSeconds(301)), NOW))
				.containsExactly(new MealViolation("recordedAt", MealRule.IN_FUTURE));
		}

	}

	@Test
	@DisplayName("여러 항목이 틀리면 모두 알려준다")
	void allViolations() {
		assertThat(policy.violations(meal(NOW.plusSeconds(301), "가".repeat(101), 501, null, null), NOW))
			.containsExactlyInAnyOrder(new MealViolation("eatenAt", MealRule.IN_FUTURE),
					new MealViolation("menuText", MealRule.MENU_TOO_LONG),
					new MealViolation("carbsG", MealRule.CARBS_OUT_OF_RANGE));
	}

	static MealInput meal(Instant eatenAt, String menu, Integer carbsG, CarbsLevel level, Instant recordedAt) {
		return new MealInput(MealType.DINNER, eatenAt, menu, carbsG, level, MealSource.APP, recordedAt);
	}

}
