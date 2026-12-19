package com.glucomate.mission.domain;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;

import com.glucomate.mission.domain.MissionRecords.Meal;
import com.glucomate.mission.domain.MissionTemplate.Comparison;

/**
 * 실험 결과 판정 (기능 명세 F-06 '결과 판정'). 기준선은 시작 전 30일, 결과 표본에서 저혈당 기준 미만 값은 뺀다.
 */
public class MissionResultJudge {

	/** M-07은 수행한 날의 다음 날 공복을 결과에 쓴다 (규칙의 '다음 날', 기록을 읽는 범위도 마지막 날 + 이만큼) */
	public static final int NEXT_DAY = 1;


	private final MissionSettings settings;

	private final MissionCopy copy;

	public MissionResultJudge(MissionSettings settings) {
		this.settings = settings;
		this.copy = new MissionCopy(settings);
	}

	/**
	 * 시작 전 기준선 기간의 평소 값. 기록 습관 실험은 null. 저혈당 기준 미만 값도 그대로 쓴다: 설정값 표
	 * mission.low-excluded는 '성공으로 판정하지 않음'이라 결과 표본에서만 뺀다 (docs/decisions.md)
	 */
	public Stat baseline(MissionTarget target, MissionRecords records, Instant startsAt) {
		var from = startsAt.minus(Duration.ofDays(settings.baselineWindowDays()));
		Predicate<Instant> inWindow = at -> !at.isBefore(from) && at.isBefore(startsAt);
		return switch (target.template().comparison()) {
			case HABIT -> null;
			case FASTING -> stat(records.fastingDays()
				.stream()
				.filter(f -> inWindow.test(f.measuredAt()))
				.map(MissionRecords.FastingDay::valueMgDl)
				.toList());
			case RISE -> {
				Set<Long> mealIds = records.meals()
					.stream()
					.filter(m -> inWindow.test(m.eatenAt()))
					.filter(m -> inScope(target, m))
					.map(Meal::id)
					.collect(Collectors.toSet());
				yield stat(records.pairs()
					.stream()
					.filter(p -> mealIds.contains(p.mealId()) && p.riseMgDl() != null)
					.map(MissionRecords.Pair::riseMgDl)
					.toList());
			}
		};
	}

	public MissionResult judge(ActiveMission mission, MissionProgress progress, MissionRecords records, ZoneId zone) {
		var target = mission.target();
		int days = progress.days().size();
		var comparison = target.template().comparison();
		if (comparison == Comparison.HABIT) {
			return new MissionResult(Verdict.HABIT, null, null, days, copy.habitMessage(target, days));
		}
		var baseline = baseline(target, records, mission.startsAt());
		var result = comparison == Comparison.RISE ? riseResult(progress, records) : fastingResult(progress, records);
		var verdict = verdict(baseline, result);
		return new MissionResult(verdict, baseline, result, days,
				copy.resultMessage(target, verdict, Math.abs(baseline.average() - result.average())));
	}

	private Stat riseResult(MissionProgress progress, MissionRecords records) {
		Set<Long> performed = Set.copyOf(progress.mealIds());
		return stat(records.pairs()
			.stream()
			.filter(p -> performed.contains(p.mealId()) && p.riseMgDl() != null)
			.filter(p -> p.afterMgDl() >= settings.lowThreshold())
			.map(MissionRecords.Pair::riseMgDl)
			.toList());
	}

	/** 수행한 저녁 다음 날의 공복 값 */
	private Stat fastingResult(MissionProgress progress, MissionRecords records) {
		var nextDays = progress.days().stream().map(d -> d.date().plusDays(NEXT_DAY)).collect(Collectors.toSet());
		return stat(records.fastingDays()
			.stream()
			.filter(f -> nextDays.contains(f.date()))
			.filter(f -> f.valueMgDl() >= settings.lowThreshold())
			.map(MissionRecords.FastingDay::valueMgDl)
			.toList());
	}

	private Verdict verdict(Stat baseline, Stat result) {
		if (baseline.count() < settings.resultMinSamples() || result.count() < settings.resultMinSamples()) {
			return Verdict.NOT_ENOUGH_DATA;
		}
		int diff = baseline.average() - result.average();
		if (Math.abs(diff) < settings.resultMinDiff()) {
			return Verdict.NO_CLEAR_DIFFERENCE;
		}
		return diff > 0 ? Verdict.IMPROVED : Verdict.HIGHER;
	}

	private static boolean inScope(MissionTarget target, Meal meal) {
		var menuId = target.menuId();
		return menuId != null ? menuId.equals(meal.menuId()) : target.coversMeal(meal.type());
	}

	private static Stat stat(List<Integer> values) {
		int average = (int) Math.round(values.stream().mapToInt(Integer::intValue).average().orElse(0));
		return new Stat(average, values.size());
	}

}
