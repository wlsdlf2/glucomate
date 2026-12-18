package com.glucomate.record.domain.fasting;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

@DisplayName("공복 기간 요약 (평균 · 목표 범위 안 비율)")
class FastingSummaryTest {

	/** 설정값 표 target.fasting-default = 80 ~ 130 */
	static final FastingTarget TARGET = new FastingTarget(80, 130);

	@Nested
	@DisplayName("평균")
	class Average {

		@Test
		@DisplayName("일별 공복 값의 평균을 mg/dL 정수로 준다")
		void average() {
			assertThat(FastingSummary.of(List.of(100, 110, 120), TARGET).averageMgDl()).isEqualTo(110);
		}

		@ParameterizedTest(name = "{0} → {1}")
		@CsvSource({ "'100,101', 101", "'100,100,101', 100", "'100,101,101', 101" })
		@DisplayName("소수점은 반올림한다 (100.5 → 101, 100.33 → 100, 100.67 → 101)")
		void halfUp(String values, int expected) {
			assertThat(FastingSummary.of(parse(values), TARGET).averageMgDl()).isEqualTo(expected);
		}

	}

	@Nested
	@DisplayName("목표 범위 안 비율")
	class InRange {

		@ParameterizedTest(name = "{0} mg/dL은 범위 안")
		@ValueSource(ints = { 80, 105, 130 })
		@DisplayName("목표 최소 · 최대와 같은 값은 범위 안이다")
		void boundariesInside(int value) {
			assertThat(FastingSummary.of(List.of(value), TARGET).inRangePercent()).isEqualTo(100);
		}

		@ParameterizedTest(name = "{0} mg/dL은 범위 밖")
		@ValueSource(ints = { 79, 131 })
		@DisplayName("목표 최소보다 1 작거나 최대보다 1 크면 범위 밖이다")
		void boundariesOutside(int value) {
			assertThat(FastingSummary.of(List.of(value), TARGET).inRangePercent()).isZero();
		}

		@ParameterizedTest(name = "{0} → {1}%")
		@CsvSource({ "'100,140,150', 33", "'100,110,150', 67", "'100,140,140,140,140,140,140,140', 13",
				"'100,110,120,130,140,150,160', 57" })
		@DisplayName("0~100 정수 퍼센트, 소수점은 반올림 (1/3 → 33, 2/3 → 67, 1/8 → 13)")
		void percentHalfUp(String values, int expected) {
			assertThat(FastingSummary.of(parse(values), TARGET).inRangePercent()).isEqualTo(expected);
		}

	}

	@Test
	@DisplayName("공복 값이 없으면 평균과 비율 모두 비어 있다 (0이 아니라 null)")
	void empty() {
		var summary = FastingSummary.of(List.of(), TARGET);

		assertThat(summary.averageMgDl()).isNull();
		assertThat(summary.inRangePercent()).isNull();
	}

	static List<Integer> parse(String csv) {
		return Arrays.stream(csv.split(",")).map(Integer::valueOf).toList();
	}

}
