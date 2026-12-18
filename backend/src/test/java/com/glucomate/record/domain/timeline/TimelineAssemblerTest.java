package com.glucomate.record.domain.timeline;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.glucomate.record.domain.query.QueryRule;
import com.glucomate.record.domain.query.QueryViolation;

/**
 * 하루 타임라인 항목 고르기 · 정렬. 공복 값은 맨 위에 따로 보여 주므로 항목에 넣지 않고, 같은 날 식사의 짝에 쓰인 혈당도
 * 식사 안에서만 보여 준다.
 */
@DisplayName("하루 타임라인")
class TimelineAssemblerTest {

	static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

	static final ZoneId NEW_YORK = ZoneId.of("America/New_York");

	static final LocalDate DEC_16 = LocalDate.of(2026, 12, 16);

	static final Optional<Long> NO_FASTING = Optional.empty();

	final TimelineAssembler assembler = new TimelineAssembler();

	@Nested
	@DisplayName("하루 범위 (사용자 타임존 00:00 ~ 다음 날 00:00 제외)")
	class DayRange {

		@Test
		@DisplayName("서울 사용자: 그날 00:00:00 · 23:59:59 기록은 나오고, 전날 23:59:59 · 다음 날 00:00:00 기록은 나오지 않는다")
		void seoulMidnight() {
			var glucose = List.of(glucose(1, seoul("2026-12-15T23:59:59")), glucose(2, seoul("2026-12-16T00:00:00")),
					glucose(3, seoul("2026-12-16T23:59:59")), glucose(4, seoul("2026-12-17T00:00:00")));

			var items = assembler.assemble(DEC_16, SEOUL, List.of(), List.of(), glucose, NO_FASTING);

			assertThat(items).extracting(TimelineItem::id).containsExactly(2L, 3L);
		}

		@Test
		@DisplayName("같은 순간이라도 뉴욕 사용자에게는 그곳 날짜로 나온다 (서울 12/17 12:00 = 뉴욕 12/16 22:00)")
		void newYork() {
			var meal = meal(1, OffsetDateTime.parse("2026-12-17T12:00:00+09:00").toInstant(), null, null);

			assertThat(assembler.assemble(DEC_16, NEW_YORK, List.of(meal), List.of(), List.of(), NO_FASTING))
				.extracting(TimelineItem::id)
				.containsExactly(1L);
			assertThat(assembler.assemble(DEC_16, SEOUL, List.of(meal), List.of(), List.of(), NO_FASTING)).isEmpty();
		}

		// PR #26 리뷰: 다음 날 00:00을 만들 수 없어 500이 되던 날짜
		@Test
		@DisplayName("표현할 수 있는 마지막 날짜(+999999999-12-31)는 날짜 범위 위반 (항목 date)")
		void lastRepresentableDate() {
			assertThat(assembler.violations(LocalDate.MAX))
				.containsExactly(new QueryViolation("date", QueryRule.DATE_OUT_OF_RANGE));
		}

		@Test
		@DisplayName("보통 날짜는 위반이 없다")
		void ordinaryDate() {
			assertThat(assembler.violations(DEC_16)).isEmpty();
		}

		@Test
		@DisplayName("하루 범위는 사용자 타임존의 그날 00:00부터 다음 날 00:00까지다")
		void range() {
			var range = assembler.dayRange(DEC_16, SEOUL);

			assertThat(range.from()).isEqualTo(seoul("2026-12-16T00:00:00"));
			assertThat(range.until()).isEqualTo(seoul("2026-12-17T00:00:00"));
		}
	}

	@Nested
	@DisplayName("정렬")
	class Order {

		@Test
		@DisplayName("식사 · 운동 · 혈당을 시각순으로 섞어 보여 준다")
		void byTime() {
			var items = assembler.assemble(DEC_16, SEOUL, List.of(meal(1, seoul("2026-12-16T12:00:00"), null, null)),
					List.of(exercise(2, seoul("2026-12-16T13:00:00"))),
					List.of(glucose(3, seoul("2026-12-16T22:00:00")), glucose(4, seoul("2026-12-16T08:00:00"))), NO_FASTING);

			assertThat(items).extracting(TimelineItem::type, TimelineItem::id)
				.containsExactly(tuple(TimelineItemType.GLUCOSE, 4L),
						tuple(TimelineItemType.MEAL, 1L),
						tuple(TimelineItemType.EXERCISE, 2L),
						tuple(TimelineItemType.GLUCOSE, 3L));
		}

		@Test
		@DisplayName("시각이 같으면 식사 → 운동 → 혈당, 같은 종류면 ID 순서")
		void sameTime() {
			var at = seoul("2026-12-16T12:00:00");

			var items = assembler.assemble(DEC_16, SEOUL, List.of(meal(9, at, null, null), meal(8, at, null, null)),
					List.of(exercise(5, at)), List.of(glucose(1, at)), NO_FASTING);

			assertThat(items).extracting(TimelineItem::id).containsExactly(8L, 9L, 5L, 1L);
		}
	}

	@Nested
	@DisplayName("혈당을 두 번 보여 주지 않기")
	class NoDuplicateGlucose {

		@Test
		@DisplayName("그날 공복 값으로 쓴 혈당은 항목에 넣지 않는다 (맨 위 공복 값으로 보여 줌)")
		void fastingNotRepeated() {
			var glucose = List.of(glucose(1, seoul("2026-12-16T07:00:00")), glucose(2, seoul("2026-12-16T22:00:00")));

			var items = assembler.assemble(DEC_16, SEOUL, List.of(), List.of(), glucose, Optional.of(1L));

			assertThat(items).extracting(TimelineItem::id).containsExactly(2L);
		}

		@Test
		@DisplayName("같은 날 식사의 식전 · 식후 값으로 쓴 혈당은 식사 안에서만 보여 준다")
		void pairedNotRepeated() {
			var lunch = meal(10, seoul("2026-12-16T12:00:00"), 1L, 2L);
			var glucose = List.of(glucose(1, seoul("2026-12-16T11:50:00")), glucose(2, seoul("2026-12-16T14:00:00")),
					glucose(3, seoul("2026-12-16T22:00:00")));

			var items = assembler.assemble(DEC_16, SEOUL, List.of(lunch), List.of(), glucose, NO_FASTING);

			assertThat(items).extracting(TimelineItem::id).containsExactly(10L, 3L);
		}

		@Test
		@DisplayName("짝에 쓰이지 않은 혈당(자기 전 등)은 혈당 항목으로 보여 준다")
		void unpairedShown() {
			var items = assembler.assemble(DEC_16, SEOUL, List.of(), List.of(),
					List.of(glucose(3, seoul("2026-12-16T22:00:00"))), NO_FASTING);

			assertThat(items).singleElement().satisfies(item -> {
				assertThat(item.type()).isEqualTo(TimelineItemType.GLUCOSE);
				assertThat(item.id()).isEqualTo(3L);
			});
		}

		@Test
		@DisplayName("전날 23:00 저녁의 식후 값(오늘 01:00)은 오늘 타임라인에 혈당 항목으로 나온다")
		void pairedWithPreviousDayMeal() {
			var dinner = meal(10, seoul("2026-12-15T23:00:00"), null, 2L);

			var items = assembler.assemble(DEC_16, SEOUL, List.of(dinner), List.of(),
					List.of(glucose(2, seoul("2026-12-16T01:00:00"))), NO_FASTING);

			assertThat(items).extracting(TimelineItem::type, TimelineItem::id)
				.containsExactly(tuple(TimelineItemType.GLUCOSE, 2L));
		}
	}

	@Nested
	@DisplayName("메뉴 추가 표시 (needsMenu)")
	class NeedsMenu {

		@ParameterizedTest(name = "메뉴 \"{0}\"이면 메뉴 추가를 표시한다")
		@NullSource
		@ValueSource(strings = { "", "   " })
		@DisplayName("메뉴가 없으면")
		void noMenu(String menuText) {
			assertThat(TimelineAssembler.needsMenu(menuText)).isTrue();
		}

		@Test
		@DisplayName("메뉴가 있으면 표시하지 않는다")
		void hasMenu() {
			assertThat(TimelineAssembler.needsMenu("김밥")).isFalse();
		}
	}

	static Instant seoul(String localDateTime) {
		return OffsetDateTime.parse(localDateTime + "+09:00").toInstant();
	}

	static MealEntry meal(long id, Instant eatenAt, Long beforeGlucoseId, Long afterGlucoseId) {
		return new MealEntry(id, eatenAt, beforeGlucoseId, afterGlucoseId);
	}

	static ExerciseEntry exercise(long id, Instant startedAt) {
		return new ExerciseEntry(id, startedAt);
	}

	static GlucoseEntry glucose(long id, Instant measuredAt) {
		return new GlucoseEntry(id, measuredAt);
	}

}
