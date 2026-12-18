package com.glucomate.record.domain.fasting;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@DisplayName("공복 자동 제안")
class FastingSuggestionTest {

	static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

	/** 서울 12월 16일 아침 */
	static final Instant MEASURED_AT = at("2026-12-16T07:00:00+09:00");

	static final List<Instant> NO_READINGS = List.of();

	/** 설정값 표 fasting.min-hours-since-meal = 8시간 */
	final FastingSuggestion suggestion = new FastingSuggestion(new FastingPolicy(Duration.ofHours(8)));

	@Nested
	@DisplayName("마지막 식사 후 경과 시간 (그날 첫 기록일 때)")
	class SinceLastMeal {

		// 설정값 표 테스트 경계: 7시간 59분 제안 안 함 · 8시간 제안
		@Test
		@DisplayName("마지막 식사 8시간 후 측정이면 공복을 제안한다")
		void eightHours() {
			var dinner = MEASURED_AT.minus(Duration.ofHours(8));

			assertThat(suggestion.suggests(MEASURED_AT, SEOUL, NO_READINGS, List.of(dinner))).isTrue();
		}

		@Test
		@DisplayName("마지막 식사 7시간 59분 후 측정이면 공복을 제안하지 않는다")
		void sevenHoursFiftyNine() {
			var dinner = MEASURED_AT.minus(Duration.ofHours(8)).plus(Duration.ofMinutes(1));

			assertThat(suggestion.suggests(MEASURED_AT, SEOUL, NO_READINGS, List.of(dinner))).isFalse();
		}

		@Test
		@DisplayName("마지막 식사 7시간 59분 59초 후 측정이면 공복을 제안하지 않는다 (초 단위까지 비교)")
		void oneSecondShort() {
			var dinner = MEASURED_AT.minus(Duration.ofHours(8)).plusSeconds(1);

			assertThat(suggestion.suggests(MEASURED_AT, SEOUL, NO_READINGS, List.of(dinner))).isFalse();
		}

		@Test
		@DisplayName("식사가 여럿이면 측정 전 가장 늦은 식사를 기준으로 한다")
		void latestMealCounts() {
			var dinner = MEASURED_AT.minus(Duration.ofHours(12));
			var lateSnack = MEASURED_AT.minus(Duration.ofHours(3));

			assertThat(suggestion.suggests(MEASURED_AT, SEOUL, NO_READINGS, List.of(dinner, lateSnack))).isFalse();
		}

		@ParameterizedTest(name = "측정 {0}분 뒤의 식사는 마지막 식사로 보지 않는다")
		@ValueSource(ints = {1, 30})
		@DisplayName("측정 시각보다 늦은 식사는 무시한다")
		void mealAfterMeasurementIgnored(int minutesAfter) {
			var dinner = MEASURED_AT.minus(Duration.ofHours(10));
			var breakfast = MEASURED_AT.plus(Duration.ofMinutes(minutesAfter));

			assertThat(suggestion.suggests(MEASURED_AT, SEOUL, NO_READINGS, List.of(dinner, breakfast))).isTrue();
		}

		@Test
		@DisplayName("측정 시각과 같은 시각의 식사는 마지막 식사다 (경과 0분이라 제안하지 않는다)")
		void mealAtSameInstant() {
			assertThat(suggestion.suggests(MEASURED_AT, SEOUL, NO_READINGS, List.of(MEASURED_AT))).isFalse();
		}

		@Test
		@DisplayName("식사 기록이 없으면 공복을 제안하지 않는다")
		void noMeals() {
			assertThat(suggestion.suggests(MEASURED_AT, SEOUL, NO_READINGS, List.of())).isFalse();
		}

		@Test
		@DisplayName("측정 전 식사가 없고 측정 후 식사만 있으면 공복을 제안하지 않는다")
		void onlyMealsAfter() {
			var breakfast = MEASURED_AT.plus(Duration.ofMinutes(30));

			assertThat(suggestion.suggests(MEASURED_AT, SEOUL, NO_READINGS, List.of(breakfast))).isFalse();
		}

	}

	@Nested
	@DisplayName("그날(사용자 타임존) 첫 혈당 기록인지")
	class FirstOfDay {

		final List<Instant> longAgoDinner = List.of(MEASURED_AT.minus(Duration.ofHours(10)));

		@Test
		@DisplayName("같은 날 더 이른 혈당 기록이 있으면 공복을 제안하지 않는다")
		void earlierReadingSameDay() {
			var earlier = at("2026-12-16T06:00:00+09:00");

			assertThat(suggestion.suggests(MEASURED_AT, SEOUL, List.of(earlier), longAgoDinner)).isFalse();
		}

		@Test
		@DisplayName("같은 날이라도 더 늦은 혈당 기록만 있으면 첫 기록이다")
		void onlyLaterReadingSameDay() {
			var later = at("2026-12-16T09:00:00+09:00");

			assertThat(suggestion.suggests(MEASURED_AT, SEOUL, List.of(later), longAgoDinner)).isTrue();
		}

		@Test
		@DisplayName("전날 서울 23:59 기록은 세지 않는다: 00:00 측정은 그날 첫 기록이다")
		void previousDayBeforeMidnight() {
			var midnight = at("2026-12-16T00:00:00+09:00");
			var dinner = at("2026-12-15T15:00:00+09:00");
			var beforeMidnight = at("2026-12-15T23:59:00+09:00");

			assertThat(suggestion.suggests(midnight, SEOUL, List.of(beforeMidnight), List.of(dinner))).isTrue();
		}

		@Test
		@DisplayName("서울 00:00 기록이 있으면 같은 날 07:00 측정은 첫 기록이 아니다")
		void midnightReadingSameDay() {
			var midnight = at("2026-12-16T00:00:00+09:00");

			assertThat(suggestion.suggests(MEASURED_AT, SEOUL, List.of(midnight), longAgoDinner)).isFalse();
		}

	}

	static Instant at(String offsetDateTime) {
		return OffsetDateTime.parse(offsetDateTime).toInstant();
	}

}
