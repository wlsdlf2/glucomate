package com.glucomate.record.domain.pairing;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.glucomate.record.domain.MealType;

@DisplayName("식사-혈당 페어링")
class MealGlucosePairingTest {

	static final Instant LUNCH_AT = OffsetDateTime.parse("2026-12-16T12:00:00+09:00").toInstant();
	static final Optional<GlucoseReading> NO_FASTING = Optional.empty();
	static final List<Meal> NO_OTHER_MEALS = List.of();

	final MealGlucosePairing pairing = new MealGlucosePairing(PairingPolicyFixture.configTableDefaults());
	final Meal lunch = new Meal(1L, MealType.LUNCH, LUNCH_AT);

	@Nested
	@DisplayName("식후 값 창 (90~150분)")
	class AfterWindow {

		// 설정값 표 테스트 경계: 90분 포함 · 150분 포함
		@ParameterizedTest(name = "식사 {0}분 후 측정값은 식후 값으로 연결된다")
		@ValueSource(ints = {90, 150})
		@DisplayName("창 안의 측정값")
		void readingInsideWindowIsAfterValue(int minutesAfterMeal) {
			var reading = reading(10L, 160, afterLunch(Duration.ofMinutes(minutesAfterMeal)));

			var pair = pairing.pair(lunch, List.of(reading), NO_FASTING, NO_OTHER_MEALS);

			assertThat(pair).map(MealGlucosePair::after).contains(reading);
		}

		// 설정값 표 테스트 경계: 89분 제외 · 151분 제외
		@ParameterizedTest(name = "식사 {0}분 후 측정값은 식후 값으로 연결되지 않는다")
		@ValueSource(ints = {89, 151})
		@DisplayName("창 밖의 측정값")
		void readingOutsideWindowIsNotAfterValue(int minutesAfterMeal) {
			var reading = reading(10L, 160, afterLunch(Duration.ofMinutes(minutesAfterMeal)));

			var pair = pairing.pair(lunch, List.of(reading), NO_FASTING, NO_OTHER_MEALS);

			assertThat(pair).isEmpty();
		}

		// 결정: 경계는 초 단위까지 비교한다
		@Test
		@DisplayName("식사 89분 59초 후 측정값은 식후 값으로 연결되지 않는다")
		void justBeforeWindowStartIsExcluded() {
			var reading = reading(10L, 160, afterLunch(Duration.ofMinutes(90).minusSeconds(1)));

			var pair = pairing.pair(lunch, List.of(reading), NO_FASTING, NO_OTHER_MEALS);

			assertThat(pair).isEmpty();
		}

		@Test
		@DisplayName("식사 150분 1초 후 측정값은 식후 값으로 연결되지 않는다")
		void justAfterWindowEndIsExcluded() {
			var reading = reading(10L, 160, afterLunch(Duration.ofMinutes(150).plusSeconds(1)));

			var pair = pairing.pair(lunch, List.of(reading), NO_FASTING, NO_OTHER_MEALS);

			assertThat(pair).isEmpty();
		}
	}

	@Nested
	@DisplayName("식후 후보가 여럿이면")
	class AfterCandidates {

		// 설정값 표 테스트 경계: 110분 · 125분 중 125분 선택
		@Test
		@DisplayName("120분에 가장 가까운 값을 고른다")
		void picksClosestToTarget() {
			var at110 = reading(10L, 170, afterLunch(Duration.ofMinutes(110)));
			var at125 = reading(11L, 150, afterLunch(Duration.ofMinutes(125)));

			var pair = pairing.pair(lunch, List.of(at110, at125), NO_FASTING, NO_OTHER_MEALS);

			assertThat(pair).map(MealGlucosePair::after).contains(at125);
		}

		// 결정: 120분과 거리가 같으면 더 이른 값
		@Test
		@DisplayName("120분과 거리가 같으면 더 이른 값을 고른다")
		void picksEarlierOnTie() {
			var at130 = reading(10L, 150, afterLunch(Duration.ofMinutes(130)));
			var at110 = reading(11L, 170, afterLunch(Duration.ofMinutes(110)));

			var pair = pairing.pair(lunch, List.of(at130, at110), NO_FASTING, NO_OTHER_MEALS);

			assertThat(pair).map(MealGlucosePair::after).contains(at110);
		}
	}

	static Instant afterLunch(Duration elapsed) {
		return LUNCH_AT.plus(elapsed);
	}

	static GlucoseReading reading(long id, int valueMgDl, Instant measuredAt) {
		return new GlucoseReading(id, valueMgDl, measuredAt);
	}
}
