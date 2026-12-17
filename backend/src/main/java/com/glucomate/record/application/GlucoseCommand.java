package com.glucomate.record.application;

import java.time.Instant;
import java.util.UUID;

import com.glucomate.record.domain.glucose.GlucoseContext;

/**
 * 혈당 기록 요청. recordedAt(기기에 입력한 시각)은 비어 있으면 서버가 받은 시각을 쓴다.
 */
public record GlucoseCommand(UUID clientRequestId, int valueMgDl, Instant measuredAt, GlucoseContext context,
		String memo, Instant recordedAt) {

}
