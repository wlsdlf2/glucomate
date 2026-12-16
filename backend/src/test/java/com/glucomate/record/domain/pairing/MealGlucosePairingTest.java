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

	@Nested
	@DisplayName("식전 값 창 (식사 30분 전 ~ 식사 시각)")
	class BeforeWindow {

		final GlucoseReading after = reading(20L, 160, afterLunch(Duration.ofMinutes(120)));

		// 설정값 표 테스트 경계: 30분 전 포함
		@Test
		@DisplayName("식사 30분 전 측정값은 식전 값이다")
		void thirtyMinutesBeforeIsIncluded() {
			var before = reading(10L, 100, beforeLunch(Duration.ofMinutes(30)));

			var pair = pairing.pair(lunch, List.of(before, after), NO_FASTING, NO_OTHER_MEALS);

			assertThat(pair).hasValueSatisfying(p -> assertThat(p.before()).isEqualTo(before));
		}

		// 창의 끝: '30분 전 ~ 식사 시각'
		@Test
		@DisplayName("식사 시각에 잰 값은 식전 값이다")
		void readingAtMealTimeIsIncluded() {
			var before = reading(10L, 100, LUNCH_AT);

			var pair = pairing.pair(lunch, List.of(before, after), NO_FASTING, NO_OTHER_MEALS);

			assertThat(pair).hasValueSatisfying(p -> assertThat(p.before()).isEqualTo(before));
		}

		// 설정값 표 테스트 경계: 31분 전 제외
		@Test
		@DisplayName("식사 31분 전 측정값은 식전 값이 아니다")
		void thirtyOneMinutesBeforeIsExcluded() {
			var tooEarly = reading(10L, 100, beforeLunch(Duration.ofMinutes(31)));

			var pair = pairing.pair(lunch, List.of(tooEarly, after), NO_FASTING, NO_OTHER_MEALS);

			assertThat(pair).hasValueSatisfying(p -> assertThat(p.before()).isNull());
		}

		// 결정: 경계는 초 단위까지 비교한다
		@Test
		@DisplayName("식사 30분 1초 전 측정값은 식전 값이 아니다")
		void justBeforeWindowStartIsExcluded() {
			var tooEarly = reading(10L, 100, beforeLunch(Duration.ofMinutes(30).plusSeconds(1)));

			var pair = pairing.pair(lunch, List.of(tooEarly, after), NO_FASTING, NO_OTHER_MEALS);

			assertThat(pair).hasValueSatisfying(p -> assertThat(p.before()).isNull());
		}

		@Test
		@DisplayName("식사 1분 후 측정값은 식전 값이 아니다")
		void readingAfterMealIsNotBeforeValue() {
			var afterEating = reading(10L, 100, afterLunch(Duration.ofMinutes(1)));

			var pair = pairing.pair(lunch, List.of(afterEating, after), NO_FASTING, NO_OTHER_MEALS);

			assertThat(pair).hasValueSatisfying(p -> assertThat(p.before()).isNull());
		}

		@Test
		@DisplayName("식전 후보가 여럿이면 식사 시각에 가장 가까운 값을 고른다")
		void picksClosestToMeal() {
			var at25 = reading(10L, 95, beforeLunch(Duration.ofMinutes(25)));
			var at5 = reading(11L, 100, beforeLunch(Duration.ofMinutes(5)));

			var pair = pairing.pair(lunch, List.of(at25, at5, after), NO_FASTING, NO_OTHER_MEALS);

			assertThat(pair).hasValueSatisfying(p -> assertThat(p.before()).isEqualTo(at5));
		}
	}

	@Nested
	@DisplayName("상승폭")
	class Rise {

		@Test
		@DisplayName("상승폭은 식후 값에서 식전 값을 뺀 값이다")
		void riseIsAfterMinusBefore() {
			var before = reading(10L, 105, beforeLunch(Duration.ofMinutes(10)));
			var after = reading(11L, 165, afterLunch(Duration.ofMinutes(120)));

			var pair = pairing.pair(lunch, List.of(before, after), NO_FASTING, NO_OTHER_MEALS);

			assertThat(pair).map(MealGlucosePair::riseMgDl).contains(60);
		}

		@Test
		@DisplayName("식후 값이 식전 값보다 낮으면 상승폭은 음수다")
		void riseCanBeNegative() {
			var before = reading(10L, 140, beforeLunch(Duration.ofMinutes(10)));
			var after = reading(11L, 125, afterLunch(Duration.ofMinutes(120)));

			var pair = pairing.pair(lunch, List.of(before, after), NO_FASTING, NO_OTHER_MEALS);

			assertThat(pair).map(MealGlucosePair::riseMgDl).contains(-15);
		}

		@Test
		@DisplayName("식전 값이 없으면 상승폭은 비어 있고 식후 값만 있다")
		void noRiseWithoutBeforeValue() {
			var after = reading(11L, 165, afterLunch(Duration.ofMinutes(120)));

			var pair = pairing.pair(lunch, List.of(after), NO_FASTING, NO_OTHER_MEALS);

			assertThat(pair).hasValueSatisfying(p -> {
				assertThat(p.after()).isEqualTo(after);
				assertThat(p.before()).isNull();
				assertThat(p.riseMgDl()).isNull();
			});
		}
	}

	@Test
	@DisplayName("식후 값이 없으면 식전 값이 있어도 페어를 만들지 않는다")
	void noPairWithoutAfterValue() {
		var before = reading(10L, 105, beforeLunch(Duration.ofMinutes(10)));

		var pair = pairing.pair(lunch, List.of(before), NO_FASTING, NO_OTHER_MEALS);

		assertThat(pair).isEmpty();
	}

	static Instant beforeLunch(Duration ahead) {
		return LUNCH_AT.minus(ahead);
	}

	static Instant afterLunch(Duration elapsed) {
		return LUNCH_AT.plus(elapsed);
	}

	static GlucoseReading reading(long id, int valueMgDl, Instant measuredAt) {
		return new GlucoseReading(id, valueMgDl, measuredAt);
	}
}
