package com.glucomate.record.application;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.glucomate.record.domain.glucose.GlucoseContext;
import com.glucomate.record.meal.MealRecord;

/**
 * 한 요청에서 바뀐 기록. 고친 기록은 바뀌기 전 · 후 값을 모두 넣는다. MealPairingService가 이것으로 다시 계산할 식사를 고른다.
 */
final class PairingChanges {

	private final List<Instant> glucoseTimes = new ArrayList<>();

	private final List<Instant> fastingTimes = new ArrayList<>();

	private final List<Instant> mealTimes = new ArrayList<>();

	private final List<Instant> exerciseTimes = new ArrayList<>();

	private final Set<Long> eatenAtChanged = new HashSet<>();

	private final List<MealRecord> removedMeals = new ArrayList<>();

	/** 혈당. 공복 기록이면 그날 아침 식사도 다시 계산한다 */
	PairingChanges glucose(Instant measuredAt, GlucoseContext context) {
		glucoseTimes.add(measuredAt);
		if (context == GlucoseContext.FASTING) {
			fastingTimes.add(measuredAt);
		}
		return this;
	}

	PairingChanges meal(Instant eatenAt) {
		mealTimes.add(eatenAt);
		return this;
	}

	PairingChanges exercise(Instant startedAt) {
		exerciseTimes.add(startedAt);
		return this;
	}

	/** 식사 시각이 바뀐 식사 (새 식사 포함). 짝이 없으면 식후 알림을 다시 계산한다 */
	PairingChanges eatenAtChanged(long mealId) {
		eatenAtChanged.add(mealId);
		return this;
	}

	/** 삭제한 식사. 짝을 지우고 식후 알림을 없앤다 */
	PairingChanges removedMeal(MealRecord meal) {
		removedMeals.add(meal);
		return meal(meal.getEatenAt());
	}

	List<Instant> glucoseTimes() {
		return glucoseTimes;
	}

	List<Instant> fastingTimes() {
		return fastingTimes;
	}

	List<Instant> mealTimes() {
		return mealTimes;
	}

	List<Instant> exerciseTimes() {
		return exerciseTimes;
	}

	boolean eatenAtChanged(MealRecord meal) {
		return eatenAtChanged.contains(meal.getId());
	}

	List<MealRecord> removedMeals() {
		return removedMeals;
	}

}
