package com.glucomate.insight.application;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.stream.Stream;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.glucomate.insight.config.DashboardProperties;
import com.glucomate.insight.domain.FastingSample;
import com.glucomate.insight.domain.ReadingContext;
import com.glucomate.insight.domain.TargetRanges;
import com.glucomate.insight.domain.dashboard.Dashboard;
import com.glucomate.insight.domain.dashboard.DashboardPeriod;
import com.glucomate.medication.MedicationReadService;
import com.glucomate.medication.MedicationReadService.Adherence;
import com.glucomate.record.RecordReadService;
import com.glucomate.record.RecordReadService.InsightInput;
import com.glucomate.record.RecordReadService.MissionInput;
import com.glucomate.user.UserService;

/** 대시보드 요약 (docs/phase5-issues.md 49번). 저장하지 않고 그때그때 계산한다. 조회라서 동의를 철회해도 볼 수 있다 */
@Service
public class DashboardService {

	private final RecordReadService records;

	private final MedicationReadService medications;

	private final UserService users;

	private final TargetRangeReader targets;

	private final DashboardProperties properties;

	private final Clock clock;

	DashboardService(RecordReadService records, MedicationReadService medications, UserService users,
			TargetRangeReader targets, DashboardProperties properties, Clock clock) {
		this.records = records;
		this.medications = medications;
		this.users = users;
		this.targets = targets;
		this.properties = properties;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	public DashboardView summary(long userId, PeriodType type) {
		var zone = users.zoneOf(userId);
		var today = LocalDate.now(clock.withZone(zone));
		var period = DashboardPeriod.endingOn(today,
				type == PeriodType.WEEK ? properties.weekDays() : properties.monthDays());
		var from = period.from().atStartOfDay(zone).toInstant();
		var input = records.missionInput(userId, period.previousFrom().atStartOfDay(zone).toInstant(),
				today.plusDays(1).atStartOfDay(zone).toInstant());

		var recorded = new HashSet<LocalDate>();
		recordTimes(input).forEach(time -> recorded.add(time.atZone(zone).toLocalDate()));
		var ranges = targets.of(userId);
		var dashboard = Dashboard.of(period, ranges,
				input.fastingDays().stream().map(d -> new FastingSample(d.date(), d.valueMgDl())).toList(),
				postMealValues(input, from), recorded, properties.minDaysForChange());
		return new DashboardView(period, ranges, dashboard,
				medications.adherence(userId, period.from(), period.to(), zone));
	}

	private static List<Integer> postMealValues(MissionInput input, Instant from) {
		return input.readings()
			.stream()
			.filter(r -> ReadingContext.valueOf(r.context()) == ReadingContext.AFTER_MEAL
					&& !r.measuredAt().isBefore(from))
			.map(InsightInput.Reading::valueMgDl)
			.toList();
	}

	private static Stream<Instant> recordTimes(MissionInput input) {
		return Stream.of(input.readings().stream().map(InsightInput.Reading::measuredAt),
				input.meals().stream().map(MissionInput.Meal::eatenAt),
				input.exercises().stream().map(MissionInput.Exercise::startedAt)).flatMap(times -> times);
	}

	public enum PeriodType {

		WEEK, MONTH

	}

	public record DashboardView(DashboardPeriod period, TargetRanges targets, Dashboard dashboard,
			Adherence medication) {
	}

}
