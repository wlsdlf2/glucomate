package com.glucomate.insight.domain;

/** 비교 그룹 하나 (차트의 막대). value는 유형마다 평균 상승폭 · 공복 평균 · 범위 밖 비율(%) */
public record InsightGroup(String key, String label, int value, int count) {
}
