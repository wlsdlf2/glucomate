package com.glucomate.record.domain.pairing;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * 기록이 바뀌었을 때 짝을 다시 계산할 식사의 범위 (식사 시각 기준). 서비스는 바뀌기 전 · 후 시각 모두로 범위를 구한다.
 */
@DisplayName("다시 계산할 식사 범위")
class PairingScopeTest {

	static final Instant AT = OffsetDateTime.parse("2026-12-16T14:00:00+09:00").toInstant();

	static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

	// 설정값 표: 식전 30분 · 식후 90~150분, 식후 운동 120분
	final PairingScope scope = new PairingScope(PairingPolicyFixture.configTableDefaults(), Duration.ofMinutes(120));

	@Nested
	@DisplayName("혈당 측정 시각이 바뀌면 (식후 창 150분 · 식전 창 30분)")
	class Glucose {

		final TimeRange range = scope.mealsAffectedByGlucose(AT);

		@Test
		@DisplayName("측정 150분 전에 먹은 식사는 다시 계산한다")
		void mealAfterWindowEnd() {
			assertThat(range.contains(AT.minus(Duration.ofMinutes(150)))).isTrue();
		}

		@Test
		@DisplayName("측정 150분 1초 전에 먹은 식사는 다시 계산하지 않는다")
		void mealJustOutsideAfterWindow() {
			assertThat(range.contains(AT.minus(Duration.ofMinutes(150)).minusSeconds(1))).isFalse();
		}

		@Test
		@DisplayName("측정 30분 후에 먹은 식사는 다시 계산한다 (식전 값)")
		void mealBeforeWindowEnd() {
			assertThat(range.contains(AT.plus(Duration.ofMinutes(30)))).isTrue();
		}

		@Test
		@DisplayName("측정 30분 1초 후에 먹은 식사는 다시 계산하지 않는다")
		void mealJustOutsideBeforeWindow() {
			assertThat(range.contains(AT.plus(Duration.ofMinutes(30)).plusSeconds(1))).isFalse();
		}
	}

	@Nested
	@DisplayName("운동 시작 시각이 바뀌면 (식후 운동 120분)")
	class Exercise {

		final TimeRange range = scope.mealsAffectedByExercise(AT);

		@Test
		@DisplayName("운동 120분 전에 먹은 식사는 다시 계산한다")
		void mealAtWindowStart() {
			assertThat(range.contains(AT.minus(Duration.ofMinutes(120)))).isTrue();
		}

		@Test
		@DisplayName("운동 120분 1초 전에 먹은 식사는 다시 계산하지 않는다")
		void mealJustOutside() {
			assertThat(range.contains(AT.minus(Duration.ofMinutes(120)).minusSeconds(1))).isFalse();
		}

		@Test
		@DisplayName("운동과 같은 시각에 먹은 식사는 다시 계산한다")
		void mealAtSameTime() {
			assertThat(range.contains(AT)).isTrue();
		}

		@Test
		@DisplayName("운동 1초 뒤에 먹은 식사는 다시 계산하지 않는다")
		void mealAfterExercise() {
			assertThat(range.contains(AT.plusSeconds(1))).isFalse();
		}
	}

	@Nested
	@DisplayName("식사 시각이 바뀌면 (그 식사 · 사이에 다른 식사가 생기거나 없어지는 앞 식사)")
	class OtherMeal {

		final TimeRange range = scope.mealsAffectedByMeal(AT);

		@Test
		@DisplayName("150분 전에 먹은 식사는 다시 계산한다")
		void earlierMealAtWindowStart() {
			assertThat(range.contains(AT.minus(Duration.ofMinutes(150)))).isTrue();
		}

		@Test
		@DisplayName("150분 1초 전에 먹은 식사는 다시 계산하지 않는다")
		void earlierMealJustOutside() {
			assertThat(range.contains(AT.minus(Duration.ofMinutes(150)).minusSeconds(1))).isFalse();
		}

		@Test
		@DisplayName("같은 시각의 식사(자기 자신 포함)는 다시 계산한다")
		void sameTime() {
			assertThat(range.contains(AT)).isTrue();
		}

		@Test
		@DisplayName("1초 뒤에 먹은 식사는 다시 계산하지 않는다")
		void laterMeal() {
			assertThat(range.contains(AT.plusSeconds(1))).isFalse();
		}
	}

	@Nested
	@DisplayName("공복 값 · 같은 날 식사가 바뀌면 그날(사용자 타임존)의 아침 식사")
	class Day {

		/** 서울 2026-12-16 23:59:59 */
		final TimeRange range = scope.day(OffsetDateTime.parse("2026-12-16T23:59:59+09:00").toInstant(), SEOUL);

		@Test
		@DisplayName("같은 날 00:00은 포함한다")
		void startOfDay() {
			assertThat(range.contains(OffsetDateTime.parse("2026-12-16T00:00:00+09:00").toInstant())).isTrue();
		}

		@Test
		@DisplayName("같은 날 23:59:59.999999는 포함한다")
		void endOfDay() {
			assertThat(range.contains(OffsetDateTime.parse("2026-12-16T23:59:59.999999+09:00").toInstant()))
				.isTrue();
		}

		@Test
		@DisplayName("다음 날 00:00은 포함하지 않는다")
		void nextDay() {
			assertThat(range.contains(OffsetDateTime.parse("2026-12-17T00:00:00+09:00").toInstant())).isFalse();
		}

		@Test
		@DisplayName("전날 23:59:59는 포함하지 않는다")
		void previousDay() {
			assertThat(range.contains(OffsetDateTime.parse("2026-12-15T23:59:59+09:00").toInstant())).isFalse();
		}
	}

}
