package com.glucomate.record.domain.fasting;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.BinaryOperator;

import com.glucomate.record.domain.pairing.GlucoseReading;

/**
 * 그날의 공복 값 고르기: 사용자 타임존 날짜별로 공복 기록 중 가장 이른 값 (같은 시각이면 먼저 저장한 기록).
 * Spring · DB에 의존하지 않는다. 입력은 이미 공복(FASTING)으로 거른 기록이다.
 */
public class DailyFastingPicker {

	private static final Comparator<GlucoseReading> EARLIEST_FIRST = Comparator
		.comparing(GlucoseReading::measuredAt)
		.thenComparingLong(GlucoseReading::id);

	private static final BinaryOperator<GlucoseReading> EARLIER = BinaryOperator.minBy(EARLIEST_FIRST);

	/** 날짜 오름차순, 하루 1건. 공복 기록이 없는 날은 없다 */
	public List<FastingDay> pick(List<GlucoseReading> fastingReadings, ZoneId zone) {
		var byDate = new TreeMap<LocalDate, GlucoseReading>();
		fastingReadings.forEach(reading -> byDate.merge(dateOf(reading, zone), reading, EARLIER));
		return byDate.entrySet().stream().map(entry -> new FastingDay(entry.getKey(), entry.getValue())).toList();
	}

	/** 그 날짜의 공복 값. 없으면 비어 있다 */
	public Optional<GlucoseReading> pickFor(LocalDate date, List<GlucoseReading> fastingReadings, ZoneId zone) {
		return fastingReadings.stream().filter(reading -> dateOf(reading, zone).equals(date)).min(EARLIEST_FIRST);
	}

	private static LocalDate dateOf(GlucoseReading reading, ZoneId zone) {
		return reading.measuredAt().atZone(zone).toLocalDate();
	}

}
