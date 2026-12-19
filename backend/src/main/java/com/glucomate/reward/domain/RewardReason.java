package com.glucomate.reward.domain;

/** 별사탕을 주는 행동 (원장 `reward_ledger.reason`). 구매(PURCHASE)는 지급이 아니라서 여기 없다 */
public enum RewardReason {

	FASTING_RECORDED(true), MEAL_RECORDED(true), PAIR_COMPLETED(true), MEDICATION_CHECKED(true),
	EXERCISE_RECORDED(true), MISSION_DAY(true),
	/** 실험 결과 · 주간 목표 · 시작 선물은 하루 총 상한 밖 */
	MISSION_RESULT(false), WEEKLY_GOAL(false), WELCOME(false);

	private final boolean dailyCapped;

	RewardReason(boolean dailyCapped) {
		this.dailyCapped = dailyCapped;
	}

	public boolean dailyCapped() {
		return dailyCapped;
	}

}
