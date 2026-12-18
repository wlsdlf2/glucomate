package com.glucomate.record.domain.pairing;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.glucomate.record.domain.MealType;

/**
 * 식사 시각 ~ 식후 측정 시각 사이에 다른 식사(간식 포함)를 먹었는지. 상승폭에 다른 식사가 섞였을 수 있다는 표시로,
 * 인사이트(Phase 3)에서 쓴다.
 */
@DisplayName("사이에 다른 식사 있음")
class OtherMealBetweenTest {

	static final Instant LUNCH_AT = OffsetDateTime.parse("2026-12-16T12:00:00+09:00").toInstant();

	/** 점심 130분 후 식후 측정 (14:10) */
	static final Instant AFTER_AT = LUNCH_AT.plus(Duration.ofMinutes(130));

	final OtherMealBetween rule = new OtherMealBetween();

	final Meal lunch = new Meal(1L, MealType.LUNCH, LUNCH_AT);

	@Test
	@DisplayName("점심 40분 뒤 간식을 먹고 점심 130분 후 측정했으면 점심 짝에는 다른 식사가 있다")
	void snackBetween() {
		var snack = new Meal(2L, MealType.SNACK, LUNCH_AT.plus(Duration.ofMinutes(40)));

		assertThat(rule.exists(lunch, AFTER_AT, List.of(lunch, snack))).isTrue();
	}

	@Test
	@DisplayName("식사 1초 뒤에 먹은 다른 식사는 사이에 있다")
	void justAfterMeal() {
		var snack = new Meal(2L, MealType.SNACK, LUNCH_AT.plusSeconds(1));

		assertThat(rule.exists(lunch, AFTER_AT, List.of(lunch, snack))).isTrue();
	}

	@Test
	@DisplayName("식후 측정 1초 전에 먹은 다른 식사는 사이에 있다")
	void justBeforeAfterReading() {
		var snack = new Meal(2L, MealType.SNACK, AFTER_AT.minusSeconds(1));

		assertThat(rule.exists(lunch, AFTER_AT, List.of(lunch, snack))).isTrue();
	}

	@Test
	@DisplayName("식후 측정과 같은 시각에 먹은 다른 식사는 사이에 없다")
	void sameTimeAsAfterReading() {
		var snack = new Meal(2L, MealType.SNACK, AFTER_AT);

		assertThat(rule.exists(lunch, AFTER_AT, List.of(lunch, snack))).isFalse();
	}

	// 결정: 같이 먹은 것이라 상승폭에 섞인다
	@Test
	@DisplayName("식사와 같은 시각에 기록한 다른 식사는 사이에 있다")
	void sameTimeAsMeal() {
		var snack = new Meal(2L, MealType.SNACK, LUNCH_AT);

		assertThat(rule.exists(lunch, AFTER_AT, List.of(lunch, snack))).isTrue();
	}

	@Test
	@DisplayName("식사 1초 전에 먹은 다른 식사는 사이에 없다")
	void beforeMeal() {
		var snack = new Meal(2L, MealType.SNACK, LUNCH_AT.minusSeconds(1));

		assertThat(rule.exists(lunch, AFTER_AT, List.of(lunch, snack))).isFalse();
	}

	@Test
	@DisplayName("식사 자신만 있으면 사이에 다른 식사가 없다")
	void onlyItself() {
		assertThat(rule.exists(lunch, AFTER_AT, List.of(lunch))).isFalse();
	}

	@Test
	@DisplayName("간식이 아니어도 끼니 종류와 상관없이 다른 식사로 본다")
	void anyMealType() {
		var breakfast = new Meal(0L, MealType.BREAKFAST, OffsetDateTime.parse("2026-12-16T07:00:00+09:00").toInstant());
		var lunchSoon = new Meal(2L, MealType.LUNCH, breakfast.eatenAt().plus(Duration.ofMinutes(60)));

		assertThat(rule.exists(breakfast, breakfast.eatenAt().plus(Duration.ofMinutes(120)),
				List.of(breakfast, lunchSoon)))
			.isTrue();
	}

}
