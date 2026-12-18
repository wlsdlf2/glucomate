package com.glucomate.insight.domain;

import java.util.List;

/** 계산 결과: 만들어진 인사이트와, 아직 없는 유형의 진행도 */
public record InsightOutcome(List<InsightResult> results, List<InsightProgress> progress) {
}
