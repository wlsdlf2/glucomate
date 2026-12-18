package com.glucomate.record;

import java.time.Instant;

/**
 * 혈당 기록이 저장됨. 혈당 수치는 담지 않는다: 보상 등 받는 쪽이 수치에 따라 달라지는 코드를 만들 수 없게.
 *
 * @param recordedAt 사용자가 기기에 입력한 시각 (보내지 않았으면 서버가 받은 시각)
 * @param receivedAt 서버가 받은 시각. 보상의 몰아 적기 · 기기 시계 판정에 쓴다
 */
public record GlucoseRecorded(long recordId, long userId, Instant measuredAt, String context, Instant recordedAt,
		Instant receivedAt) {

}
