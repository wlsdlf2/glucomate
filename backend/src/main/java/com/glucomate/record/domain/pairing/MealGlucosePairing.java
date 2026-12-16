package com.glucomate.record.domain.pairing;

import java.time.Duration;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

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
		return readings.stream()
				.filter(reading -> isInAfterWindow(meal, reading))
				.min(Comparator
						.comparing((GlucoseReading reading) -> distanceFromTarget(meal, reading))
						.thenComparing(GlucoseReading::measuredAt))
				.map(after -> new MealGlucosePair(meal.id(), null, after, null));
	}

	private boolean isInAfterWindow(Meal meal, GlucoseReading reading) {
		var elapsed = Duration.between(meal.eatenAt(), reading.measuredAt());
		return elapsed.compareTo(policy.afterMin()) >= 0 && elapsed.compareTo(policy.afterMax()) <= 0;
	}

	private Duration distanceFromTarget(Meal meal, GlucoseReading reading) {
		var elapsed = Duration.between(meal.eatenAt(), reading.measuredAt());
		return elapsed.minus(policy.afterTarget()).abs();
	}
}
