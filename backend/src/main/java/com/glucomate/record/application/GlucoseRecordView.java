package com.glucomate.record.application;

import java.time.Instant;

import com.glucomate.record.domain.glucose.GlucoseContext;
import com.glucomate.record.domain.glucose.SafetyNotice;

/**
 * 혈당 기록 응답. pairedMealId는 이 혈당을 식후 값으로 쓰는 식사(여럿이면 가장 늦게 먹은 식사), 없으면 null. version은 수정 요청에 그대로 보낸다.
 */
public record GlucoseRecordView(long id, int valueMgDl, Instant measuredAt, GlucoseContext context, String memo,
		Long pairedMealId, SafetyNotice safetyNotice, long version) {

}
