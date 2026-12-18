package com.glucomate.record.application;

import java.time.Instant;

import com.glucomate.record.domain.glucose.GlucoseContext;
import com.glucomate.record.domain.glucose.SafetyNotice;

/**
 * 혈당 기록 응답. pairedMealId는 자동 페어링(12번) 전까지 null. version은 수정 요청에 그대로 보낸다.
 */
public record GlucoseRecordView(long id, int valueMgDl, Instant measuredAt, GlucoseContext context, String memo,
		Long pairedMealId, SafetyNotice safetyNotice, long version) {

}
