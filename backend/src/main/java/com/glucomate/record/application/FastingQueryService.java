package com.glucomate.record.application;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.glucomate.common.error.CommonErrorCode;
import com.glucomate.common.error.GlucomateException;
import com.glucomate.common.error.GlucomateException.FieldViolation;
import com.glucomate.record.domain.fasting.DailyFastingPicker;
import com.glucomate.record.domain.fasting.FastingDay;
import com.glucomate.record.domain.fasting.FastingQueryPolicy;
import com.glucomate.record.domain.fasting.FastingSuggestion;
import com.glucomate.record.domain.fasting.FastingSummary;
import com.glucomate.record.domain.fasting.FastingTarget;
import com.glucomate.record.domain.pairing.GlucoseReading;
import com.glucomate.record.glucose.GlucoseRecord;
import com.glucomate.record.glucose.GlucoseRecordRepository;
import com.glucomate.record.meal.MealRecordRepository;
import com.glucomate.user.UserService;

/**
 * 일별 공복 조회와 공복 자동 제안. 날짜 → UTC 구간 변환과 조회만 하고 판정은 도메인 규칙이 한다.
 * 조회라서 민감정보 동의를 철회해도 허용한다 (열람은 정보주체 권리).
 */
@Service
public class FastingQueryService {

	private final GlucoseRecordRepository glucoseRecords;

	private final MealRecordRepository mealRecords;

	private final UserService userService;

	private final DailyFastingPicker picker;

	private final FastingSuggestion suggestion;

	private final FastingQueryPolicy queryPolicy;

	FastingQueryService(GlucoseRecordRepository glucoseRecords, MealRecordRepository mealRecords,
			UserService userService, DailyFastingPicker picker, FastingSuggestion suggestion,
			FastingQueryPolicy queryPolicy) {
		this.glucoseRecords = glucoseRecords;
		this.mealRecords = mealRecords;
		this.userService = userService;
		this.picker = picker;
		this.suggestion = suggestion;
		this.queryPolicy = queryPolicy;
	}

	/** 사용자 타임존의 from ~ to 날짜(둘 다 포함)의 일별 공복 값, 평균, 지금 목표 범위 안 비율 */
	@Transactional(readOnly = true)
	public FastingDaysView daily(long userId, LocalDate from, LocalDate to) {
		validate(from, to);
		var zone = userService.zoneOf(userId);
		var readings = glucoseRecords
			.findFasting(userId, from.atStartOfDay(zone).toInstant(), to.plusDays(1).atStartOfDay(zone).toInstant())
			.stream()
			.map(FastingQueryService::readingOf)
			.toList();
		var days = picker.pick(readings, zone);
		var target = userService.fastingTargetOf(userId);
		var summary = FastingSummary.of(days.stream().map(day -> day.reading().valueMgDl()).toList(),
				new FastingTarget(target.min(), target.max()));
		return new FastingDaysView(days.stream().map(FastingQueryService::viewOf).toList(), summary.averageMgDl(),
				summary.inRangePercent(), new FastingDaysView.Target(target.min(), target.max()));
	}

	/** 그 시각에 기록하려는 혈당의 측정 구분 기본값을 '공복'으로 제안할지 */
	@Transactional(readOnly = true)
	public boolean suggestsFasting(long userId, Instant measuredAt) {
		var zone = userService.zoneOf(userId);
		var day = measuredAt.atZone(zone).toLocalDate();
		var readingTimes = glucoseRecords.findMeasuredTimes(userId, day.atStartOfDay(zone).toInstant(),
				day.plusDays(1).atStartOfDay(zone).toInstant());
		var lastMeal = Optional.ofNullable(mealRecords.findLastEatenAtOnOrBefore(userId, measuredAt));
		return suggestion.suggests(measuredAt, zone, readingTimes, lastMeal.map(List::of).orElse(List.of()));
	}

	private void validate(LocalDate from, LocalDate to) {
		var violations = queryPolicy.violations(from, to);
		if (!violations.isEmpty()) {
			// 조회 조건은 API 명세에 전용 코드가 없어 항목 코드도 VALIDATION_FAILED (기록 목록과 같음)
			throw new GlucomateException(CommonErrorCode.VALIDATION_FAILED, violations.stream()
				.map(v -> new FieldViolation(v.field(), CommonErrorCode.VALIDATION_FAILED))
				.toList());
		}
	}

	private static GlucoseReading readingOf(GlucoseRecord record) {
		return new GlucoseReading(record.getId(), record.getValueMgDl(), record.getMeasuredAt());
	}

	private static FastingDayView viewOf(FastingDay day) {
		var reading = day.reading();
		return new FastingDayView(day.date(), reading.id(), reading.valueMgDl(), reading.measuredAt());
	}

}
