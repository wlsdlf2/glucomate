package com.glucomate.record.application;

import java.time.Instant;
import java.time.LocalDate;

/**
 * 그날(사용자 타임존 날짜)의 공복 값.
 */
public record FastingDayView(LocalDate date, long recordId, int valueMgDl, Instant measuredAt) {

}
