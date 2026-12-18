package com.glucomate.record.domain.timeline;

import java.time.Instant;

/** 타임라인에 넣을 혈당 */
public record GlucoseEntry(long id, Instant measuredAt) {

}
