package com.glucomate.notification.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class RecordGapTest {

	static final RecordGap GAP = new RecordGap(3, 8, 29, 7);

	@ParameterizedTest(name = "마지막 기록 후 {0}일 → {1}")
	@CsvSource({ "0, NORMAL", "2, NORMAL", "3, DAILY_NUDGE", "7, DAILY_NUDGE", "8, WEEKLY_NUDGE", "28, WEEKLY_NUDGE",
			"29, PAUSED" })
	@DisplayName("기록 공백 단계: 1~2일 평소, 3~7일 하루 1번 상기, 8~28일 주 1번, 29일부터 중단")
	void stage(int days, RecordGap.Stage expected) {
		assertThat(GAP.stageOf(days)).isEqualTo(expected);
	}

	@ParameterizedTest(name = "{0}일째 → {1}")
	@CsvSource({ "8, true", "9, false", "14, false", "15, true", "22, true", "28, false" })
	@DisplayName("주 1번 단계는 단계가 시작된 날부터 7일마다")
	void weekly(int days, boolean nudges) {
		assertThat(GAP.nudgesOn(days)).isEqualTo(nudges);
	}

	@Test
	@DisplayName("일 수가 오름차순이 아니면 시작하지 않는다")
	void invalid() {
		assertThatThrownBy(() -> new RecordGap(8, 3, 29, 7)).isInstanceOf(IllegalArgumentException.class);
	}

	@ParameterizedTest(name = "{0}일째 → {1}")
	@CsvSource({ "0, false", "7, false", "8, true", "28, true", "29, true", "300, true" })
	@DisplayName("주 1번 단계(8일)부터 돌아오면 복귀 환영 화면을 보인다")
	void welcomesBack(int days, boolean welcomes) {
		assertThat(new RecordGap(3, 8, 29, 7).welcomesBack(days)).isEqualTo(welcomes);
	}

}
