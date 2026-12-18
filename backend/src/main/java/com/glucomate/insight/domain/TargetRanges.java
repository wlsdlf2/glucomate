package com.glucomate.insight.domain;

/** 사용자의 목표 범위 (둘 다 포함) */
public record TargetRanges(int fastingMin, int fastingMax, int postMealMin, int postMealMax) {
}
