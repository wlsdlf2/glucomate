package com.glucomate.mission.domain;

/** 평균(반올림한 정수 mg/dL)과 표본 수. 표본이 없으면 평균 0 */
public record Stat(int average, int count) {
}
