package com.glucomate.mission.domain;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** 판정에 쓰는 기록 (record 공개 서비스에서 읽은 값) */
public record MissionRecords(List<Meal> meals, List<Pair> pairs, List<Reading> readings, List<FastingDay> fastingDays,
		List<Exercise> exercises) {

	/**
	 * @param carbs 탄수 정도, 적지 않았으면 null
	 * @param menuId 즐겨찾기 메뉴 id, 메뉴가 없으면 null
	 * @param missionId 식사를 넣은 실험, 없으면 null
	 */
	public record Meal(long id, MealKind type, Instant eatenAt, CarbsLevel carbs, Long menuId, String menuText,
			Long missionId) {
	}

	/** 식후 값이 있는 짝. 식전 값 · 상승폭은 없을 수 있음 */
	public record Pair(long mealId, Integer beforeMgDl, int afterMgDl, Integer riseMgDl) {
	}

	public record Reading(long id, Instant measuredAt, int valueMgDl) {
	}

	/** 그날(사용자 현지)의 공복 값 */
	public record FastingDay(LocalDate date, int valueMgDl, Instant measuredAt, long recordId) {
	}

	public record Exercise(long id, Instant startedAt) {
	}

}
