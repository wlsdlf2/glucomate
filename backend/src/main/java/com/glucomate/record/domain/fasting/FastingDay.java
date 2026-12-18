package com.glucomate.record.domain.fasting;

import java.time.LocalDate;

import com.glucomate.record.domain.pairing.GlucoseReading;

/**
 * 그날(사용자 타임존 날짜)의 공복 값.
 */
public record FastingDay(LocalDate date, GlucoseReading reading) {

}
