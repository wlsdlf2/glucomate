package com.glucomate.mission.domain;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

import com.glucomate.mission.domain.MissionRecords.Exercise;
import com.glucomate.mission.domain.MissionRecords.FastingDay;
import com.glucomate.mission.domain.MissionRecords.Meal;
import com.glucomate.mission.domain.MissionRecords.Pair;
import com.glucomate.mission.domain.MissionRecords.Reading;

/** 실험 규칙 테스트용 값. 시각은 서울 기준으로 적는다 */
final class MissionSamples {

	static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

	/** 설정값 표 3절 + 저혈당 기준 70, 이른 저녁 기준 20시, 걷기 권유 15분, 식후 측정 목표 120분 */
	static final MissionSettings SETTINGS = new MissionSettings(2, 3, 7, 3, 2, 30, 3, 10, 60, 20, 70, 15, 120);

	/** 실험 시작: 2026-12-14(월) 09:00 서울 */
	static final LocalDate START_DATE = LocalDate.of(2026, 12, 14);

	static final Instant STARTS_AT = at(START_DATE, 9, 0);

	private MissionSamples() {
	}

	static Instant at(LocalDate date, int hour, int minute) {
		return LocalDateTime.of(date, java.time.LocalTime.of(hour, minute)).atZone(SEOUL).toInstant();
	}

	static Instant day(int dayNumber, int hour, int minute) {
		return at(START_DATE.plusDays(dayNumber - 1L), hour, minute);
	}

	static ActiveMission mission(long id, MissionTarget target) {
		return new ActiveMission(id, target, null, STARTS_AT, new MissionPeriod(START_DATE, 7), 3);
	}

	static ActiveMission mission(long id, MissionTarget target, CarbsLevel usualCarbs) {
		return new ActiveMission(id, target, usualCarbs, STARTS_AT, new MissionPeriod(START_DATE, 7), 3);
	}

	static MissionTarget target(MissionTemplate template, MealKind mealType) {
		return new MissionTarget(template, mealType, null, null, null);
	}

	/** 기록 묶음을 조금씩 쌓는 도우미 */
	static final class Records {

		final List<Meal> meals = new ArrayList<>();

		final List<Pair> pairs = new ArrayList<>();

		final List<Reading> readings = new ArrayList<>();

		final List<FastingDay> fastingDays = new ArrayList<>();

		final List<Exercise> exercises = new ArrayList<>();

		private long nextId = 1;

		Meal meal(MealKind type, Instant eatenAt, CarbsLevel carbs, Long menuId, Long missionId) {
			var meal = new Meal(nextId++, type, eatenAt, carbs, menuId, null, missionId);
			meals.add(meal);
			return meal;
		}

		Meal meal(MealKind type, Instant eatenAt) {
			return meal(type, eatenAt, null, null, null);
		}

		/** 식전 · 식후 값이 모두 있는 짝 */
		Records pair(Meal meal, int before, int after) {
			pairs.add(new Pair(meal.id(), before, after, after - before));
			return this;
		}

		/** 식후 값만 있는 짝 */
		Records afterOnly(Meal meal, int after) {
			pairs.add(new Pair(meal.id(), null, after, null));
			return this;
		}

		Records reading(Instant measuredAt, int value) {
			readings.add(new Reading(nextId++, measuredAt, value));
			return this;
		}

		Records fasting(LocalDate date, int hour, int value) {
			fastingDays.add(new FastingDay(date, value, at(date, hour, 0), nextId++));
			return this;
		}

		Records exercise(Instant startedAt) {
			exercises.add(new Exercise(nextId++, startedAt));
			return this;
		}

		MissionRecords build() {
			return new MissionRecords(List.copyOf(meals), List.copyOf(pairs), List.copyOf(readings),
					List.copyOf(fastingDays), List.copyOf(exercises));
		}

	}

}
