package com.glucomate.record.application;

import java.time.Instant;

import com.glucomate.record.domain.glucose.GlucoseContext;
import com.glucomate.record.domain.glucose.SafetyNotice;

/**
 * 혈당 기록 응답. pairedMealId는 자동 페어링(12번) 전까지 null.
 */
public record GlucoseRecordView(long id, int valueMgDl, Instant measuredAt, GlucoseContext context, String memo,
		Long pairedMealId, SafetyNotice safetyNotice) {

}
