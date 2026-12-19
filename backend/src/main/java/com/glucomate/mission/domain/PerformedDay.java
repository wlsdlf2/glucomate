package com.glucomate.mission.domain;

import java.time.Instant;
import java.time.LocalDate;

/**
 * 실험을 수행한 날 하나.
 *
 * @param date 사용자 현지 날짜
 * @param recordType 근거 기록 종류 (MEAL · GLUCOSE)
 * @param performedAt 그날 처음 수행한 기록의 시각 (식사 · 측정 시각)
 */
public record PerformedDay(LocalDate date, String recordType, long recordId, Instant performedAt) {
}
