package com.glucomate.insight.domain;

import java.time.Instant;

/** 혈당 측정 하나 */
public record GlucoseSample(Instant measuredAt, int valueMgDl, ReadingContext context) {
}
