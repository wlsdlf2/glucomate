package com.glucomate.insight.application;

import org.springframework.stereotype.Component;

import com.glucomate.insight.domain.TargetRanges;
import com.glucomate.user.UserService;

/** 프로필의 공복 · 식후 목표 범위 (인사이트와 대시보드가 같은 기준을 쓰게) */
@Component
class TargetRangeReader {

	private final UserService users;

	TargetRangeReader(UserService users) {
		this.users = users;
	}

	TargetRanges of(long userId) {
		var fasting = users.fastingTargetOf(userId);
		var postMeal = users.postMealTargetOf(userId);
		// 식후 목표의 최소를 정하지 않았으면 공복 목표의 최소를 아래 기준으로 쓴다 (docs/decisions.md)
		return new TargetRanges(fasting.min(), fasting.max(),
				postMeal.min() != null ? postMeal.min() : fasting.min(), postMeal.max());
	}

}
