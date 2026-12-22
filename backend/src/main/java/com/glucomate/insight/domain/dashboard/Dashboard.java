package com.glucomate.insight.domain.dashboard;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

import com.glucomate.insight.domain.FastingSample;
import com.glucomate.insight.domain.TargetRanges;

/**
 * 기간 요약: 공복(하루 한 값) · 식후 · 기록한 날. 값이 없으면 평균 · 비교는 null (0이 아님).
 *
 * @param recordedDays 기간 안에서 혈당 · 식사 · 운동을 하나라도 기록한 날 수
 */
public record Dashboard(Fasting fasting, PostMeal postMeal, int recordedDays) {

	/**
	 * @param changeMgDl 이번 평균 − 앞 기간 평균 (반올림한 평균끼리). 두 기간 모두 값이 충분할 때만
	 * @param days 날짜 오름차순. 공복 기록이 없는 날은 없다
	 */
	public record Fasting(Integer averageMgDl, Integer changeMgDl, int inRangeCount, int count,
			List<FastingSample> days) {
	}

	public record PostMeal(Integer averageMgDl, int inRangeCount, int count) {
	}

	/**
	 * @param fastingDays 앞 기간 첫날부터 오늘까지의 일별 공복 값
	 * @param postMealValues 이번 기간의 식후 측정값
	 * @param recordedDates 기록이 있는 날 (기간 밖은 세지 않음)
	 * @param minDaysForChange 두 기간에 공복 값이 각각 이만큼 있어야 비교한다
	 */
	public static Dashboard of(DashboardPeriod period, TargetRanges targets, Collection<FastingSample> fastingDays,
			List<Integer> postMealValues, Set<LocalDate> recordedDates, int minDaysForChange) {
		var current = fastingDays.stream()
			.filter(day -> period.contains(day.date()))
			.sorted(Comparator.comparing(FastingSample::date))
			.toList();
		var values = current.stream().map(FastingSample::valueMgDl).toList();
		var previous = fastingDays.stream()
			.filter(day -> !day.date().isBefore(period.previousFrom()) && day.date().isBefore(period.from()))
			.map(FastingSample::valueMgDl)
			.toList();
		var average = average(values);
		var change = values.size() >= minDaysForChange && previous.size() >= minDaysForChange
				? Integer.valueOf(average - average(previous)) : null;
		return new Dashboard(
				new Fasting(average, change, inRange(values, targets.fastingMin(), targets.fastingMax()), values.size(),
						current),
				new PostMeal(average(postMealValues),
						inRange(postMealValues, targets.postMealMin(), targets.postMealMax()), postMealValues.size()),
				(int) recordedDates.stream().filter(period::contains).count());
	}

	private static int inRange(List<Integer> values, int min, int max) {
		return (int) values.stream().filter(value -> value >= min && value <= max).count();
	}

	private static Integer average(List<Integer> values) {
		if (values.isEmpty()) {
			return null;
		}
		long sum = values.stream().mapToLong(Integer::longValue).sum();
		return BigDecimal.valueOf(sum)
			.divide(BigDecimal.valueOf(values.size()), 0, RoundingMode.HALF_UP)
			.intValueExact();
	}

}
