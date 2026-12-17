package com.glucomate.record.domain.glucose;

import java.time.Instant;

/**
 * 혈당 기록 요청 값. memo · recordedAt은 비어 있을 수 있다.
 */
public record GlucoseInput(int valueMgDl, Instant measuredAt, GlucoseContext context, String memo,
		Instant recordedAt) {

}
