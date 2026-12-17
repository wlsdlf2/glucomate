package com.glucomate.record.domain.glucose;

import java.time.Duration;

/**
 * 기록 입력의 허용 범위.
 *
 * @param glucoseMin 혈당 최솟값 (glucose.min-mg-dl)
 * @param glucoseMax 혈당 최댓값 (glucose.max-mg-dl)
 * @param memoMaxLength 메모 최대 글자 수 (record.memo-max-length)
 * @param futureTolerance 서버 시각보다 미래로 허용하는 기기 시계 오차 (record.future-tolerance)
 */
public record RecordLimits(int glucoseMin, int glucoseMax, int memoMaxLength, Duration futureTolerance) {

}
