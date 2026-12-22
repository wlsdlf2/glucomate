package com.glucomate.insight.domain.dashboard;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.glucomate.insight.domain.FastingSample;
import com.glucomate.insight.domain.TargetRanges;

@DisplayName("대시보드 요약")
class DashboardTest {

	static final LocalDate TODAY = LocalDate.of(2026, 12, 16);

	/** 최근 7일(12-10 ~ 12-16), 두 기간 모두 공복 3일 이상이어야 비교 */
	final DashboardPeriod period = DashboardPeriod.endingOn(TODAY, 7);

	final TargetRanges targets = new TargetRanges(80, 130, 80, 180);

	final List<FastingSample> fasting = new ArrayList<>();

	final List<Integer> postMeal = new ArrayList<>();

	@Test
	@DisplayName("기간은 오늘을 포함한 n일이고, 비교하는 앞 기간은 그 바로 앞 n일")
	void period() {
		assertThat(period.from()).isEqualTo(LocalDate.of(2026, 12, 10));
		assertThat(period.to()).isEqualTo(TODAY);
		assertThat(period.previousFrom()).isEqualTo(LocalDate.of(2026, 12, 3));
	}

	@Test
	@DisplayName("기록이 없으면 평균 · 비교는 없음(0이 아님), 횟수는 0")
	void empty() {
		var summary = summary();

		assertThat(summary.fasting()).isEqualTo(new Dashboard.Fasting(null, null, 0, 0, List.of()));
		assertThat(summary.postMeal()).isEqualTo(new Dashboard.PostMeal(null, 0, 0));
		assertThat(summary.recordedDays()).isZero();
	}

	@ParameterizedTest(name = "공복 {0} → 범위 안 {1}")
	@CsvSource({ "79, 0", "80, 1", "130, 1", "131, 0" })
	@DisplayName("공복 목표 범위의 양 끝은 범위 안")
	void fastingRange(int value, int inRange) {
		day(0, value);

		assertThat(summary().fasting().inRangeCount()).isEqualTo(inRange);
	}

	@ParameterizedTest(name = "식후 {0} → 범위 안 {1}")
	@CsvSource({ "79, 0", "80, 1", "180, 1", "181, 0" })
	@DisplayName("식후 목표 범위의 양 끝은 범위 안")
	void postMealRange(int value, int inRange) {
		postMeal.add(value);

		assertThat(summary().postMeal()).isEqualTo(new Dashboard.PostMeal(value, inRange, 1));
	}

	@Test
	@DisplayName("평균은 반올림하고, 앞 기간의 공복은 이번 평균 · 추이에 섞이지 않는다")
	void average() {
		day(0, 100);
		day(6, 101);
		day(7, 300);

		var result = summary().fasting();

		assertThat(result.averageMgDl()).isEqualTo(101);
		assertThat(result.count()).isEqualTo(2);
		assertThat(result.days()).extracting(FastingSample::date).containsExactly(TODAY.minusDays(6), TODAY);
	}

	@ParameterizedTest(name = "이번 {0}일 · 앞 {1}일 → 비교 {2}")
	@CsvSource({ "3, 3, true", "2, 3, false", "3, 2, false" })
	@DisplayName("두 기간 모두 공복이 3일 이상일 때만 앞 기간과 비교한다")
	void change(int current, int previous, boolean compared) {
		for (int i = 0; i < current; i++) {
			day(i, 110);
		}
		for (int i = 0; i < previous; i++) {
			day(7 + i, 115);
		}

		assertThat(summary().fasting().changeMgDl()).isEqualTo(compared ? -5 : null);
	}

	@Test
	@DisplayName("기록한 날은 이번 기간 것만 센다")
	void recordedDays() {
		var summary = Dashboard.of(period, targets, fasting, postMeal,
				Set.of(TODAY, TODAY.minusDays(6), TODAY.minusDays(7)), 3);

		assertThat(summary.recordedDays()).isEqualTo(2);
	}

	void day(int daysAgo, int value) {
		fasting.add(new FastingSample(TODAY.minusDays(daysAgo), value));
	}

	Dashboard summary() {
		return Dashboard.of(period, targets, fasting, postMeal, Set.of(), 3);
	}

}
