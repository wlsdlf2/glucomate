package com.glucomate.notification.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class AlarmCopyTest {

	@Test
	@DisplayName("복약 알림은 약을 챙기라고 하지 않고 등록한 복약 시간임을 알려 준다")
	void medicationTitleSaysRegisteredTime() {
		var alarm = new Alarm(AlarmType.MEDICATION, "key", null, null, null, 1L, "AFTER_BREAKFAST", "아침 식후", null);

		var message = AlarmCopy.message(alarm);

		assertThat(message.title()).isEqualTo("등록한 아침 식후 복약 시간이에요");
	}

}
