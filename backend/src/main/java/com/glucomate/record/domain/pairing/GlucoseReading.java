package com.glucomate.record.domain.pairing;

import java.time.Instant;

/**
 * 페어링에 필요한 혈당 측정 정보. measuredAt은 실제 측정 시각이다.
 */
public record GlucoseReading(long id, int valueMgDl, Instant measuredAt) {
}
