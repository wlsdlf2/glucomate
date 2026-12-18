package com.glucomate.insight.domain;

import java.time.LocalDate;

/** 사용자 타임존의 그날 공복 값 */
public record FastingSample(LocalDate date, int valueMgDl) {
}
