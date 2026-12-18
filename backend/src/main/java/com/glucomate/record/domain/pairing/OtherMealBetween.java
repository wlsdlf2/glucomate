package com.glucomate.record.domain.pairing;

import java.time.Instant;
import java.util.List;

/**
 * 식사 시각(포함) ~ 식후 측정 시각(제외) 사이에 다른 식사(간식 포함)를 먹었는지. 상승폭에 다른 식사가 섞였을 수 있다는
 * 표시로, 인사이트(Phase 3)에서 쓴다. 같은 시각에 기록한 다른 식사는 같이 먹은 것으로 보고 사이에 있다고 본다.
 * Spring · DB에 의존하지 않는다.
 */
public class OtherMealBetween {

	public boolean exists(Meal meal, Instant afterMeasuredAt, List<Meal> meals) {
		return meals.stream()
			.filter(other -> other.id() != meal.id())
			.anyMatch(other -> !other.eatenAt().isBefore(meal.eatenAt()) && other.eatenAt().isBefore(afterMeasuredAt));
	}

}
