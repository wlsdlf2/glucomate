package com.glucomate.record.domain.timeline;

import java.time.Instant;

/** 타임라인에 넣을 운동 */
public record ExerciseEntry(long id, Instant startedAt) {

}
