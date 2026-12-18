package com.glucomate.insight.domain;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

/** 테스트용 입력. 오늘은 서울 2026-12-16, 시각은 서울 기준으로 적는다 */
final class Samples {

	static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

	static final LocalDate TODAY = LocalDate.of(2026, 12, 16);

	static final TargetRanges TARGETS = new TargetRanges(80, 130, 80, 180);

	/** 설정값 표(2절)와 docs/decisions.md의 값 (운영 값은 application.yml의 glucomate.insight.*) */
	static final InsightSettings SETTINGS = new InsightSettings(30, 5, 5, 4, 3, 20, 4, 4, 45, 75,
			java.util.List.of(0, 6, 12, 18), 20, 7);

	private Samples() {
	}

	static Instant at(LocalDate date, int hour, int minute) {
		return LocalDateTime.of(date, java.time.LocalTime.of(hour, minute)).atZone(SEOUL).toInstant();
	}

	static Instant daysAgo(int days, int hour) {
		return at(TODAY.minusDays(days), hour, 0);
	}

	/** 식전 · 식후가 모두 있는 짝 (상승폭 rise) */
	static MealSample paired(MealKind kind, int rise) {
		return new MealSample(kind, daysAgo(1, 12), null, null, null, null, rise, 100 + rise, false);
	}

	static MealSample withCarbs(CarbsLevel level, int rise) {
		return new MealSample(MealKind.LUNCH, daysAgo(1, 12), level, null, null, null, rise, 100 + rise, false);
	}

	static MealSample withCarbsG(int grams, int rise) {
		return new MealSample(MealKind.LUNCH, daysAgo(1, 12), null, grams, null, null, rise, 100 + rise, false);
	}

	static MealSample withExercise(boolean exercise, int rise) {
		return new MealSample(MealKind.LUNCH, daysAgo(1, 12), null, null, null, null, rise, 100 + rise, exercise);
	}

	static MealSample withMenu(long menuId, String name, int rise) {
		return new MealSample(MealKind.LUNCH, daysAgo(1, 12), null, null, menuId, name, rise, 100 + rise, false);
	}

	/** 식후 값만 있는 짝 (식전 없음) */
	static MealSample afterOnly(MealKind kind, int after) {
		return new MealSample(kind, daysAgo(1, 12), null, null, null, null, null, after, false);
	}

	static List<MealSample> times(int count, java.util.function.Supplier<MealSample> sample) {
		var list = new ArrayList<MealSample>();
		for (int i = 0; i < count; i++) {
			list.add(sample.get());
		}
		return list;
	}

	static InsightData data(List<MealSample> meals) {
		return new InsightData(meals, List.of(), List.of(), TARGETS, SEOUL, TODAY);
	}

	static InsightData readings(List<GlucoseSample> readings) {
		return new InsightData(List.of(), readings, List.of(), TARGETS, SEOUL, TODAY);
	}

	static InsightData fasting(List<FastingSample> days, List<MealSample> meals) {
		return new InsightData(meals, List.of(), days, TARGETS, SEOUL, TODAY);
	}

	@SafeVarargs
	static <T> List<T> concat(List<T>... lists) {
		var all = new ArrayList<T>();
		for (var list : lists) {
			all.addAll(list);
		}
		return all;
	}

}
