package com.glucomate.record.config;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * 입력 범위 설정값이 DB(V5 · V6)의 CHECK · 길이보다 넓으면, 검증은 통과하고 저장에서 500이 난다.
 * 그래서 앱이 시작할 때 막는다.
 */
@DisplayName("기록 입력 범위 설정")
class RecordConfigTest {

	final RecordConfig config = new RecordConfig();

	static final Duration TOLERANCE = Duration.ofMinutes(5);

	@Test
	@DisplayName("지금 설정값(혈당 20~600 · 메모 200 · 메뉴 100 · 탄수화물 500 · 운동 1~600)이면 시작한다")
	void currentSettings() {
		assertThatCode(() -> {
			config.glucoseRecordPolicy(20, 600, 200, TOLERANCE);
			config.mealRecordPolicy(100, 500, TOLERANCE);
			config.exerciseRecordPolicy(1, 600, TOLERANCE);
		}).doesNotThrowAnyException();
	}

	@Nested
	@DisplayName("DB 허용 범위를 벗어나면 시작하지 않는다")
	class OutsideDatabaseLimits {

		@ParameterizedTest(quoteTextArguments = false, name = "혈당 {0} ~ {1} → {2}")
		@CsvSource({ "19, 600, glucomate.glucose.min-mg-dl", "20, 601, glucomate.glucose.max-mg-dl" })
		void glucose(int min, int max, String key) {
			assertThatThrownBy(() -> config.glucoseRecordPolicy(min, max, 200, TOLERANCE))
				.isInstanceOf(IllegalStateException.class)
				.hasMessageContaining(key);
		}

		@Test
		@DisplayName("메모 최대 201자 → glucomate.record.memo-max-length")
		void memo() {
			assertThatThrownBy(() -> config.glucoseRecordPolicy(20, 600, 201, TOLERANCE))
				.isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("glucomate.record.memo-max-length");
		}

		@Test
		@DisplayName("메뉴 최대 101자 → glucomate.meal.menu-max-length")
		void menu() {
			assertThatThrownBy(() -> config.mealRecordPolicy(101, 500, TOLERANCE))
				.isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("glucomate.meal.menu-max-length");
		}

		@Test
		@DisplayName("탄수화물 최대 501g → glucomate.meal.carbs-max-g")
		void carbs() {
			assertThatThrownBy(() -> config.mealRecordPolicy(100, 501, TOLERANCE))
				.isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("glucomate.meal.carbs-max-g");
		}

		@ParameterizedTest(quoteTextArguments = false, name = "운동 {0} ~ {1}분 → {2}")
		@CsvSource({ "0, 600, glucomate.exercise.duration-min-minutes",
				"1, 601, glucomate.exercise.duration-max-minutes" })
		void duration(int min, int max, String key) {
			assertThatThrownBy(() -> config.exerciseRecordPolicy(min, max, TOLERANCE))
				.isInstanceOf(IllegalStateException.class)
				.hasMessageContaining(key);
		}

	}

}
