package com.glucomate.mission;

import java.time.Instant;

/** 끝난 실험의 결과를 처음 봤다 (reward → 결과 확인 별사탕, 결과가 어떻든). 다시 봐도 발행하지 않는다 */
public record MissionResultChecked(long userId, long missionId, Instant checkedAt) {
}
