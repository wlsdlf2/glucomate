package com.glucomate.insight;

/**
 * 인사이트가 새로 생기거나 값이 바뀌었다 (mission → 새 미션 제안, notification → 새 인사이트 알림). 조건이 깨져 사라진
 * 것은 발행하지 않는다.
 */
public record InsightUpdated(long userId, long insightId, String type, String subjectKey) {
}
