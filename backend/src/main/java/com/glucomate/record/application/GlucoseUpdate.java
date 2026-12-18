package com.glucomate.record.application;

import java.time.Instant;

import com.glucomate.record.domain.glucose.GlucoseContext;

/**
 * 혈당 기록 수정 요청: 수정 가능한 항목 전체와 앱이 읽어 온 version. memo가 비어 있으면 메모를 비운다.
 */
public record GlucoseUpdate(long version, int valueMgDl, Instant measuredAt, GlucoseContext context, String memo) {

}
