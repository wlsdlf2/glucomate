package com.glucomate.insight.domain;

import java.time.Instant;

/** 혈당 측정 하나. context는 record의 측정 구분 코드 (FASTING, BEFORE_MEAL, AFTER_MEAL …) */
public record GlucoseSample(Instant measuredAt, int valueMgDl, String context) {
}
