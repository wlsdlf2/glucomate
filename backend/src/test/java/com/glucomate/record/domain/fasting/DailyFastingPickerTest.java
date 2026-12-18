package com.glucomate.record.domain.fasting;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import com.glucomate.record.domain.pairing.GlucoseReading;

@DisplayName("그날의 공복 값")
class DailyFastingPickerTest {

	static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

	static final ZoneId NEW_YORK = ZoneId.of("America/New_York");

	static final LocalDate DEC_15 = LocalDate.of(2026, 12, 15);

	static final LocalDate DEC_16 = LocalDate.of(2026, 12, 16);

	final DailyFastingPicker picker = new DailyFastingPicker();

	@Nested
	@DisplayName("하루에 공복 기록이 여러 건이면")
	class SeveralInOneDay {

		@Test
		@DisplayName("가장 이른 값이 그날의 공복 값이다")
		void earliestWins() {
			var early = reading(1L, 110, "2026-12-15T06:30:00+09:00");
			var late = reading(2L, 95, "2026-12-15T09:00:00+09:00");

			assertThat(picker.pick(List.of(late, early), SEOUL)).containsExactly(new FastingDay(DEC_15, early));
		}

		@Test
		@DisplayName("측정 시각이 같으면 먼저 저장한 기록(ID가 작은 것)이 그날의 공복 값이다")
		void sameTimeBySmallerId() {
			var first = reading(1L, 110, "2026-12-15T06:30:00+09:00");
			var second = reading(2L, 95, "2026-12-15T06:30:00+09:00");

			assertThat(picker.pick(List.of(second, first), SEOUL)).containsExactly(new FastingDay(DEC_15, first));
		}

	}

	@Nested
	@DisplayName("자정 경계 (사용자 타임존)")
	class Midnight {

		// 설정값 표 테스트 경계: fasting.daily-pick — 사용자 타임존 자정 경계
		@Test
		@DisplayName("서울 23:59 기록과 00:00 기록은 서로 다른 날의 공복 값이다")
		void seoulMidnightSplitsDays() {
			var beforeMidnight = reading(1L, 110, "2026-12-15T23:59:00+09:00");
			var atMidnight = reading(2L, 95, "2026-12-16T00:00:00+09:00");

			assertThat(picker.pick(List.of(atMidnight, beforeMidnight), SEOUL)).containsExactly(
					new FastingDay(DEC_15, beforeMidnight),
					new FastingDay(DEC_16, atMidnight));
		}

		@Test
		@DisplayName("같은 두 기록도 뉴욕 타임존이면 같은 날(12월 15일)로 묶여 더 이른 값만 남는다")
		void sameInstantsInNewYorkAreOneDay() {
			var beforeMidnight = reading(1L, 110, "2026-12-15T23:59:00+09:00");
			var atMidnight = reading(2L, 95, "2026-12-16T00:00:00+09:00");

			assertThat(picker.pick(List.of(atMidnight, beforeMidnight), NEW_YORK))
				.containsExactly(new FastingDay(LocalDate.of(2026, 12, 15), beforeMidnight));
		}

		@Test
		@DisplayName("UTC로는 같은 날이어도 서울 날짜가 다르면 다른 날이다 (UTC 날짜로 나누지 않는다)")
		void notSplitByUtcDate() {
			// 둘 다 UTC 12월 15일
			var dec15Seoul = reading(1L, 110, "2026-12-15T08:00:00+09:00");
			var dec16Seoul = reading(2L, 95, "2026-12-16T08:00:00+09:00");

			assertThat(picker.pick(List.of(dec15Seoul, dec16Seoul), SEOUL)).extracting(FastingDay::date)
				.containsExactly(DEC_15, DEC_16);
		}

	}

	@Nested
	@DisplayName("여러 날")
	class SeveralDays {

		@Test
		@DisplayName("날짜 오름차순으로 하루 1건씩 준다")
		void oneEachDayAscending() {
			var dec16 = reading(1L, 100, "2026-12-16T07:00:00+09:00");
			var dec14 = reading(2L, 101, "2026-12-14T07:00:00+09:00");
			var dec14Later = reading(3L, 102, "2026-12-14T08:00:00+09:00");

			assertThat(picker.pick(List.of(dec16, dec14Later, dec14), SEOUL)).containsExactly(
					new FastingDay(LocalDate.of(2026, 12, 14), dec14),
					new FastingDay(DEC_16, dec16));
		}

		@Test
		@DisplayName("공복 기록이 없으면 빈 목록")
		void none() {
			assertThat(picker.pick(List.of(), SEOUL)).isEmpty();
		}

	}

	@Nested
	@DisplayName("특정 날짜의 공복 값 (페어링용)")
	class ForOneDay {

		@Test
		@DisplayName("그 날짜(사용자 타임존)의 가장 이른 공복 값을 준다")
		void earliestOfThatDay() {
			var dec15 = reading(1L, 110, "2026-12-15T23:59:00+09:00");
			var dec16Early = reading(2L, 95, "2026-12-16T00:00:00+09:00");
			var dec16Late = reading(3L, 99, "2026-12-16T07:00:00+09:00");

			assertThat(picker.pickFor(DEC_16, List.of(dec15, dec16Late, dec16Early), SEOUL)).contains(dec16Early);
		}

		@Test
		@DisplayName("그 날짜에 공복 기록이 없으면 비어 있다")
		void noneThatDay() {
			var dec15 = reading(1L, 110, "2026-12-15T23:59:00+09:00");

			assertThat(picker.pickFor(DEC_16, List.of(dec15), SEOUL)).isEmpty();
		}

	}

	static GlucoseReading reading(long id, int value, String measuredAt) {
		return new GlucoseReading(id, value, at(measuredAt));
	}

	static Instant at(String offsetDateTime) {
		return OffsetDateTime.parse(offsetDateTime).toInstant();
	}

}
