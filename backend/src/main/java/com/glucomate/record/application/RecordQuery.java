package com.glucomate.record.application;

import java.time.Instant;

/**
 * 기록 목록 조회 조건. 기간은 from 포함 · to 제외, size · cursor는 비어 있을 수 있다.
 */
public record RecordQuery(Instant from, Instant to, Integer size, String cursor) {

}
