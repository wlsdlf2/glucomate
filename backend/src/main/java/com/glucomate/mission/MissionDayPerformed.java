package com.glucomate.mission;

import java.time.Instant;
import java.time.LocalDate;

/**
 * 실험을 새로 수행한 날 (reward → 실험 하루 별사탕). 기록을 지웠다가 같은 날 다시 수행하면 다시 발행한다 (보상은
 * MISSION_DAY:{실험 id}:{날짜}로 한 번만). 혈당 수치는 담지 않는다.
 *
 * @param date 수행한 날 (사용자 현지)
 * @param performedAt 그날 처음 수행한 기록의 시각 (식사 · 측정 시각)
 * @param recordedAt 보상 규칙의 '입력 시각'. 실험 하루는 서버가 계산하므로 계산한 시각을 넣는다
 * @param receivedAt 보상 규칙의 '받은 시각'. recordedAt과 같은 값이라 몰아 적기(입력 시각이 받은 시각보다 많이 이름)로 보지 않는다.
 *        기록 이벤트와 같은 보상 입력 모양을 쓰려고 둘 다 둔다
 */
public record MissionDayPerformed(long userId, long missionId, LocalDate date, Instant performedAt,
		Instant recordedAt, Instant receivedAt) {
}
