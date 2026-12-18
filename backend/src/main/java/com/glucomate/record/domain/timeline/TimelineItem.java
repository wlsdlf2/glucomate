package com.glucomate.record.domain.timeline;

import java.time.Instant;

/** 타임라인 항목: 종류, 기록 ID, 정렬에 쓰는 시각 */
public record TimelineItem(TimelineItemType type, long id, Instant at) {

}
