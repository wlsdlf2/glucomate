package com.glucomate.reward.domain;

import java.util.List;
import java.util.Objects;

/**
 * 별사탕 지급량 (기능 명세 F-11 '지급 표 · 지급 규칙'). 상한까지 남은 만큼만 주고, 못 주면 0.
 * 한 번만 주는 지급(시작 선물 · 실험 결과 · 주간 목표)의 중복은 원장의 멱등 키가 막는다.
 */
public class RewardPolicy {

	private static final String SNACK = "SNACK";

	private final RewardSettings settings;

	public RewardPolicy(RewardSettings settings) {
		this.settings = settings;
	}

	/**
	 * @param today 행동한 날(사용자 현지 날짜)에 이미 준 별사탕
	 */
	public int amountFor(RewardAction action, List<Grant> today, UserLimits limits) {
		if (!onTime(action) || kindCapReached(action, today, limits)) {
			return 0;
		}
		int base = settings.baseAmount(action.reason());
		if (!action.reason().dailyCapped()) {
			return base;
		}
		int earned = today.stream().filter(g -> g.reason().dailyCapped()).mapToInt(Grant::amount).sum();
		return Math.clamp(settings.dailyCap() - earned, 0, base);
	}

	/** 몰아 적기 · 기기 시계 조작이 아닌지. 아니면 기록은 저장하되 보상 없음 (주간 목표의 기록한 날로도 세지 않음) */
	public boolean onTime(RewardAction action) {
		return !(action.effectiveAt().isBefore(action.recordedAt().minus(settings.backfillCutoff()))
				|| action.recordedAt().isBefore(action.receivedAt().minus(settings.clockSkewLimit())));
	}

	private boolean kindCapReached(RewardAction action, List<Grant> today, UserLimits limits) {
		var reason = action.reason();
		if (reason == RewardReason.MEAL_RECORDED && SNACK.equals(action.detail())) {
			return true;
		}
		long given = today.stream()
			.filter(g -> g.reason() == reason && g.amount() > 0)
			.filter(g -> reason != RewardReason.MEAL_RECORDED || Objects.equals(g.detail(), action.detail()))
			.count();
		return switch (reason) {
			case FASTING_RECORDED, MEAL_RECORDED, EXERCISE_RECORDED, MISSION_DAY -> given >= 1;
			case PAIR_COMPLETED -> given >= limits.pairMeals();
			case MEDICATION_CHECKED -> given >= limits.medicationTimes();
			case MISSION_RESULT, WEEKLY_GOAL, WELCOME -> false;
		};
	}

}
