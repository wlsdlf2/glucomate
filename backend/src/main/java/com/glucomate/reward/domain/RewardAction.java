package com.glucomate.reward.domain;

import java.time.Instant;

/**
 * 보상을 줄지 따져 볼 행동 하나. 혈당 수치는 일부러 받지 않는다 (보상은 행동에만).
 *
 * @param detail 종류 안의 구분 (식사 기록은 끼니: BREAKFAST · LUNCH · DINNER · SNACK), 없으면 null
 * @param actionAt 실제 행동 시각 (측정 · 식사 · 운동 시각)
 * @param recordedAt 사용자가 기기에 입력한 시각
 * @param receivedAt 서버가 받은 시각
 */
public record RewardAction(RewardReason reason, String detail, Instant actionAt, Instant recordedAt,
		Instant receivedAt) {

	/** 하루 · 몰아 적기를 따지는 행동 시각. 서버가 받은 시각보다 늦으면(미래) 받은 시각으로 본다 (내일 몫을 미리 받지 않게) */
	public Instant effectiveAt() {
		return actionAt.isAfter(receivedAt) ? receivedAt : actionAt;
	}

}
