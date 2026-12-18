package com.glucomate.reward.application;

/**
 * 지급의 근거 기록과 멱등 키.
 *
 * @param type 근거 종류 (GLUCOSE · MEAL · EXERCISE …)
 * @param idempotencyKey 사용자 안에서 한 번만 (예: MEAL:640, PAIR:512). 이벤트가 다시 와도 원장은 한 줄
 */
public record RewardSource(String type, long id, String idempotencyKey) {
}
