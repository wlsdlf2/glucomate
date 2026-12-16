package com.glucomate.record.domain.pairing;

import java.time.Duration;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

import com.glucomate.record.domain.MealType;

/**
 * 식사-혈당 페어링 규칙. Spring · DB · 현재 시각에 의존하지 않는다.
 */
public class MealGlucosePairing {

	private final PairingPolicy policy;

	public MealGlucosePairing(PairingPolicy policy) {
		this.policy = policy;
	}

	/**
	 * @param meal 페어를 만들 식사
	 * @param readings 식사 주변의 혈당 측정값
	 * @param dayFasting 식사한 날(사용자 타임존)의 공복 값
	 * @param sameDayMeals 같은 날의 다른 식사 (공복 측정과 아침 사이에 식사가 있었는지 확인용)
	 * @return 식후 값이 없으면 비어 있다
	 */
	public Optional<MealGlucosePair> pair(
			Meal meal,
			List<GlucoseReading> readings,
			Optional<GlucoseReading> dayFasting,
			List<Meal> sameDayMeals) {
		return findAfter(meal, readings).map(after -> {
			var before = findBefore(meal, readings)
					.or(() -> fastingForBreakfast(meal, dayFasting, sameDayMeals))
					.orElse(null);
			var rise = before == null ? null : after.valueMgDl() - before.valueMgDl();
			return new MealGlucosePair(meal.id(), before, after, rise);
		});
	}

	// 식후 창 안에서 목표 시각(120분)에 가장 가까운 값, 같은 거리면 더 이른 값
	private Optional<GlucoseReading> findAfter(Meal meal, List<GlucoseReading> readings) {
		return readings.stream()
				.filter(reading -> isInAfterWindow(elapsedSinceMeal(meal, reading)))
				.min(Comparator
						.comparing((GlucoseReading reading) -> distanceFromTarget(elapsedSinceMeal(meal, reading)))
						.thenComparing(GlucoseReading::measuredAt));
	}

	// 식전 창 안에서 식사 시각에 가장 가까운 값 = 가장 늦게 잰 값
	private Optional<GlucoseReading> findBefore(Meal meal, List<GlucoseReading> readings) {
		return readings.stream()
				.filter(reading -> isInBeforeWindow(elapsedSinceMeal(meal, reading)))
				.max(Comparator.comparing(GlucoseReading::measuredAt));
	}

	// 아침 식전 값이 없으면 그날 공복 값. 공복 측정과 아침 사이에 다른 식사가 없을 때만
	private Optional<GlucoseReading> fastingForBreakfast(
			Meal meal, Optional<GlucoseReading> dayFasting, List<Meal> sameDayMeals) {
		if (!policy.breakfastUsesFasting() || meal.type() != MealType.BREAKFAST) {
			return Optional.empty();
		}
		return dayFasting
				.filter(fasting -> !fasting.measuredAt().isAfter(meal.eatenAt()))
				.filter(fasting -> noOtherMealBetween(fasting, meal, sameDayMeals));
	}

	private boolean noOtherMealBetween(GlucoseReading fasting, Meal breakfast, List<Meal> sameDayMeals) {
		return sameDayMeals.stream()
				.filter(other -> other.id() != breakfast.id())
				.noneMatch(other -> other.eatenAt().isAfter(fasting.measuredAt())
						&& other.eatenAt().isBefore(breakfast.eatenAt()));
	}

	// 식사 시각부터 측정 시각까지. 식사 전에 잰 값이면 음수
	private Duration elapsedSinceMeal(Meal meal, GlucoseReading reading) {
		return Duration.between(meal.eatenAt(), reading.measuredAt());
	}

	private boolean isInBeforeWindow(Duration elapsed) {
		return !elapsed.isPositive() && elapsed.negated().compareTo(policy.beforeWindow()) <= 0;
	}

	private boolean isInAfterWindow(Duration elapsed) {
		return elapsed.compareTo(policy.afterMin()) >= 0 && elapsed.compareTo(policy.afterMax()) <= 0;
	}

	private Duration distanceFromTarget(Duration elapsed) {
		return elapsed.minus(policy.afterTarget()).abs();
	}
}
