package com.glucomate.record;

import java.time.Instant;

/**
 * 혈당 기록이 저장됨. 혈당 수치는 담지 않는다: 보상 등 받는 쪽이 수치에 따라 달라지는 코드를 만들 수 없게.
 */
public record GlucoseRecorded(long recordId, long userId, Instant measuredAt, String context) {

}
