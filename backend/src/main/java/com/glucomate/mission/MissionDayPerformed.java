package com.glucomate.mission;

import java.time.Instant;
import java.time.LocalDate;

/**
 * 실험을 새로 수행한 날 (reward → 실험 하루 별사탕). 기록을 지웠다가 같은 날 다시 수행하면 다시 발행한다 (보상은
 * MISSION_DAY:{실험 id}:{날짜}로 한 번만). 혈당 수치는 담지 않는다.
 *
 * @param date 수행한 날 (사용자 현지)
 * @param performedAt 그날 처음 수행한 기록의 시각 (식사 · 측정 시각)
 * @param recordedAt 수행을 계산한 서버 시각 (보상의 몰아 적기 판정)
 * @param receivedAt 수행을 계산한 서버 시각
 */
public record MissionDayPerformed(long userId, long missionId, LocalDate date, Instant performedAt,
		Instant recordedAt, Instant receivedAt) {
}
