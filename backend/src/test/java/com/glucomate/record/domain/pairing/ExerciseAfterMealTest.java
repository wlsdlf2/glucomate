package com.glucomate.record.domain.pairing;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@DisplayName("식후 운동 여부")
class ExerciseAfterMealTest {

	static final Instant MEAL_AT = OffsetDateTime.parse("2026-12-16T12:00:00+09:00").toInstant();

	// 설정값 표 exercise.after-meal-window-minutes = 120
	final ExerciseAfterMeal rule = new ExerciseAfterMeal(Duration.ofMinutes(120));

	// 설정값 표 테스트 경계: 120분 포함. 식사와 같은 시각에 시작한 운동도 식후 운동
	@ParameterizedTest(name = "식사 {0}분 후 시작한 운동은 식후 운동이다")
	@ValueSource(ints = { 0, 30, 120 })
	@DisplayName("창 안에서 시작한 운동")
	void inside(int minutesAfterMeal) {
		assertThat(rule.exists(MEAL_AT, List.of(afterMeal(Duration.ofMinutes(minutesAfterMeal))))).isTrue();
	}

	// 설정값 표 테스트 경계: 121분 제외
	@Test
	@DisplayName("식사 121분 후 시작한 운동은 식후 운동이 아니다")
	void minute121() {
		assertThat(rule.exists(MEAL_AT, List.of(afterMeal(Duration.ofMinutes(121))))).isFalse();
	}

	// 결정: 페어링과 같이 초 단위까지 비교한다
	@Test
	@DisplayName("식사 120분 1초 후 시작한 운동은 식후 운동이 아니다")
	void justAfterWindow() {
		assertThat(rule.exists(MEAL_AT, List.of(afterMeal(Duration.ofMinutes(120).plusSeconds(1))))).isFalse();
	}

	@Test
	@DisplayName("식사 1초 전에 시작한 운동은 식후 운동이 아니다")
	void beforeMeal() {
		assertThat(rule.exists(MEAL_AT, List.of(MEAL_AT.minusSeconds(1)))).isFalse();
	}

	@Test
	@DisplayName("운동 기록이 없으면 식후 운동이 아니다")
	void noExercise() {
		assertThat(rule.exists(MEAL_AT, List.of())).isFalse();
	}

	@Test
	@DisplayName("운동 여럿 중 하나라도 창 안에서 시작했으면 식후 운동이다")
	void anyInside() {
		var starts = List.of(MEAL_AT.minusSeconds(60), afterMeal(Duration.ofMinutes(200)),
				afterMeal(Duration.ofMinutes(45)));

		assertThat(rule.exists(MEAL_AT, starts)).isTrue();
	}

	@Nested
	@DisplayName("운동 쪽에서 볼 때 (타임라인 운동 항목)")
	class FromExercise {

		static final Instant EXERCISE_AT = OffsetDateTime.parse("2026-12-16T14:00:00+09:00").toInstant();

		// 설정값 표 테스트 경계: 120분 포함
		@ParameterizedTest(name = "운동 {0}분 전에 먹은 식사가 있으면 식후 운동이다")
		@ValueSource(ints = { 0, 70, 120 })
		@DisplayName("창 안의 식사")
		void inside(int minutesBeforeExercise) {
			var meals = List.of(EXERCISE_AT.minus(Duration.ofMinutes(minutesBeforeExercise)));

			assertThat(rule.followsMeal(EXERCISE_AT, meals)).isTrue();
		}

		// 설정값 표 테스트 경계: 121분 제외
		@Test
		@DisplayName("운동 121분 전에 먹은 식사만 있으면 식후 운동이 아니다")
		void minute121() {
			assertThat(rule.followsMeal(EXERCISE_AT, List.of(EXERCISE_AT.minus(Duration.ofMinutes(121))))).isFalse();
		}

		@Test
		@DisplayName("운동을 시작한 뒤에 먹은 식사는 보지 않는다")
		void mealAfterExercise() {
			assertThat(rule.followsMeal(EXERCISE_AT, List.of(EXERCISE_AT.plusSeconds(1)))).isFalse();
		}

		@Test
		@DisplayName("식사 기록이 없으면 식후 운동이 아니다")
		void noMeal() {
			assertThat(rule.followsMeal(EXERCISE_AT, List.of())).isFalse();
		}

		@Test
		@DisplayName("식사 여럿 중 하나라도 창 안이면 식후 운동이다")
		void anyInside() {
			var meals = List.of(EXERCISE_AT.minus(Duration.ofMinutes(300)), EXERCISE_AT.minus(Duration.ofMinutes(30)));

			assertThat(rule.followsMeal(EXERCISE_AT, meals)).isTrue();
		}

	}


	static Instant afterMeal(Duration elapsed) {
		return MEAL_AT.plus(elapsed);
	}

}
