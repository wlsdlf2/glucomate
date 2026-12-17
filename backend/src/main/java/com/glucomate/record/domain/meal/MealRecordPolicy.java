package com.glucomate.record.domain.meal;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * 식사 기록 입력 규칙. Spring · DB에 의존하지 않는다.
 */
public class MealRecordPolicy {

	private final MealLimits limits;

	public MealRecordPolicy(MealLimits limits) {
		this.limits = limits;
	}

	/**
	 * 규칙에 맞지 않는 항목. 비어 있으면 저장할 수 있다.
	 */
	public List<MealViolation> violations(MealInput input, Instant now) {
		var violations = new ArrayList<MealViolation>();
		var latest = now.plus(limits.futureTolerance());
		if (input.eatenAt().isAfter(latest)) {
			violations.add(new MealViolation("eatenAt", MealRule.IN_FUTURE));
		}
		if (input.recordedAt() != null && input.recordedAt().isAfter(latest)) {
			violations.add(new MealViolation("recordedAt", MealRule.IN_FUTURE));
		}
		// 이모지처럼 두 char인 글자도 1자로 센다 (PostgreSQL varchar 길이와 같음)
		var menu = input.menuText();
		if (menu != null && menu.codePointCount(0, menu.length()) > limits.menuMaxLength()) {
			violations.add(new MealViolation("menuText", MealRule.MENU_TOO_LONG));
		}
		if (input.carbsG() != null && input.carbsLevel() != null) {
			violations.add(new MealViolation("carbsG", MealRule.CARBS_BOTH_GIVEN));
		}
		else if (input.carbsG() != null && (input.carbsG() < 0 || input.carbsG() > limits.carbsMaxG())) {
			violations.add(new MealViolation("carbsG", MealRule.CARBS_OUT_OF_RANGE));
		}
		return List.copyOf(violations);
	}

}
