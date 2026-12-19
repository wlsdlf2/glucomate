package com.glucomate.medication;

import java.time.Instant;
import java.time.LocalDate;

/**
 * 복약 시점을 그날 처음 체크했다 (먹었어요 · 못 먹었어요 모두). 상태를 바꿔도 다시 내지 않는다. 약 이름은 담지 않는다.
 *
 * @param checkedAt 체크한 서버 시각 (행동 · 입력 · 받은 시각 모두)
 */
public record MedicationChecked(long userId, long scheduleId, LocalDate date, Instant checkedAt) {
}
