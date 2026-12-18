package com.glucomate.record.domain.meal;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

@DisplayName("식후 알림 상태 변경")
class PostMealAlarmTest {

	static final Instant AT = Instant.parse("2026-12-16T01:30:00Z");

	static final Instant LATER = AT.plusSeconds(1);

	@Nested
	@DisplayName("식사 시각 수정 (changeTo)")
	class ChangeTo {

		@Test
		@DisplayName("알림 시각이 같으면 그대로 (순번도 그대로)")
		void sameTime() {
			assertThat(new PostMealAlarm(AT, 1).changeTo(AT)).isEqualTo(new PostMealAlarm(AT, 1));
		}

		@Test
		@DisplayName("알림 시각이 1초라도 바뀌면 새 시각, 순번 + 1")
		void otherTime() {
			assertThat(new PostMealAlarm(AT, 1).changeTo(LATER)).isEqualTo(new PostMealAlarm(LATER, 2));
		}

		@Test
		@DisplayName("알림이 없다가 생기면 순번 + 1")
		void noneToTime() {
			assertThat(new PostMealAlarm(null, 0).changeTo(AT)).isEqualTo(new PostMealAlarm(AT, 1));
		}

		@Test
		@DisplayName("알림이 있다가 없어지면(새 시각이 이미 지남) 순번 + 1")
		void timeToNone() {
			assertThat(new PostMealAlarm(AT, 3).changeTo(null)).isEqualTo(new PostMealAlarm(null, 4));
		}

		@Test
		@DisplayName("알림이 없고 계속 없으면 그대로")
		void noneToNone() {
			assertThat(new PostMealAlarm(null, 2).changeTo(null)).isEqualTo(new PostMealAlarm(null, 2));
		}

	}

	@Nested
	@DisplayName("식사 삭제 (cancel)")
	class Cancel {

		@Test
		@DisplayName("알림이 있으면 없음, 순번 + 1")
		void hadAlarm() {
			assertThat(new PostMealAlarm(AT, 3).cancel()).isEqualTo(new PostMealAlarm(null, 4));
		}

		@Test
		@DisplayName("알림이 이미 없으면 그대로")
		void noAlarm() {
			assertThat(new PostMealAlarm(null, 2).cancel()).isEqualTo(new PostMealAlarm(null, 2));
		}

	}

}
