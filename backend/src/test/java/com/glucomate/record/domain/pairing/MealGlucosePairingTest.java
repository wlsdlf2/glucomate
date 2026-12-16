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

	@Nested
	@DisplayName("아침 식사의 공복 값 대체")
	class BreakfastFasting {

		// 아침 08:00, 공복 07:00 (식전 창 밖), 식후 10:00
		static final Instant BREAKFAST_AT = OffsetDateTime.parse("2026-12-16T08:00:00+09:00").toInstant();

		final Meal breakfast = new Meal(2L, MealType.BREAKFAST, BREAKFAST_AT);
		final GlucoseReading fasting = reading(30L, 110, BREAKFAST_AT.minus(Duration.ofMinutes(60)));
		final GlucoseReading after = reading(31L, 170, BREAKFAST_AT.plus(Duration.ofMinutes(120)));

		@Test
		@DisplayName("아침 식전 값이 없으면 그날 공복 값을 식전 값으로 쓴다")
		void usesFastingWhenNoBeforeValue() {
			var pair = pairing.pair(breakfast, List.of(after), Optional.of(fasting), NO_OTHER_MEALS);

			assertThat(pair).hasValueSatisfying(p -> {
				assertThat(p.before()).isEqualTo(fasting);
				assertThat(p.riseMgDl()).isEqualTo(60);
			});
		}

		// 설정값 표 테스트 경계: 사이에 간식 기록이 있으면 미사용
		@Test
		@DisplayName("공복 측정과 아침 사이에 간식 기록이 있으면 공복 값을 쓰지 않는다")
		void skipsFastingWhenSnackInBetween() {
			var snack = new Meal(3L, MealType.SNACK, BREAKFAST_AT.minus(Duration.ofMinutes(40)));

			var pair = pairing.pair(breakfast, List.of(after), Optional.of(fasting), List.of(snack));

			assertThat(pair).hasValueSatisfying(p -> assertThat(p.before()).isNull());
		}

		@Test
		@DisplayName("같은 날 식사 목록에 그 아침 자신이 들어 있어도 공복 값을 쓴다")
		void ignoresBreakfastItselfInSameDayMeals() {
			var pair = pairing.pair(breakfast, List.of(after), Optional.of(fasting), List.of(breakfast));

			assertThat(pair).hasValueSatisfying(p -> assertThat(p.before()).isEqualTo(fasting));
		}

		@Test
		@DisplayName("아침 이후에 먹은 식사는 공복 값 사용을 막지 않는다")
		void laterMealDoesNotBlockFasting() {
			var lunch = new Meal(4L, MealType.LUNCH, BREAKFAST_AT.plus(Duration.ofHours(4)));

			var pair = pairing.pair(breakfast, List.of(after), Optional.of(fasting), List.of(lunch));

			assertThat(pair).hasValueSatisfying(p -> assertThat(p.before()).isEqualTo(fasting));
		}

		@Test
		@DisplayName("30분 창에 식전 값이 있으면 공복 값보다 창의 값을 쓴다")
		void prefersBeforeWindowValue() {
			var before = reading(32L, 120, BREAKFAST_AT.minus(Duration.ofMinutes(10)));

			var pair = pairing.pair(breakfast, List.of(before, after), Optional.of(fasting), NO_OTHER_MEALS);

			assertThat(pair).hasValueSatisfying(p -> assertThat(p.before()).isEqualTo(before));
		}

		@Test
		@DisplayName("공복 값을 아침 식사보다 늦게 쟀으면 쓰지 않는다")
		void skipsFastingMeasuredAfterBreakfast() {
			var lateFasting = reading(30L, 110, BREAKFAST_AT.plus(Duration.ofMinutes(20)));

			var pair = pairing.pair(breakfast, List.of(after), Optional.of(lateFasting), NO_OTHER_MEALS);

			assertThat(pair).hasValueSatisfying(p -> assertThat(p.before()).isNull());
		}

		@Test
		@DisplayName("점심에는 공복 값을 쓰지 않는다")
		void lunchDoesNotUseFasting() {
			var lunchAfter = reading(33L, 170, afterLunch(Duration.ofMinutes(120)));

			var pair = pairing.pair(lunch, List.of(lunchAfter), Optional.of(fasting), NO_OTHER_MEALS);

			assertThat(pair).hasValueSatisfying(p -> assertThat(p.before()).isNull());
		}

		@Test
		@DisplayName("breakfast-use-fasting 설정이 꺼져 있으면 공복 값을 쓰지 않는다")
		void skipsFastingWhenDisabled() {
			var disabled = new MealGlucosePairing(PairingPolicyFixture.withoutBreakfastFasting());

			var pair = disabled.pair(breakfast, List.of(after), Optional.of(fasting), NO_OTHER_MEALS);

			assertThat(pair).hasValueSatisfying(p -> assertThat(p.before()).isNull());
		}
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
