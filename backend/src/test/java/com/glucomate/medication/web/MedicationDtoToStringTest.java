package com.glucomate.medication.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.glucomate.medication.domain.MedicationSlot;
import com.glucomate.medication.domain.RepeatType;

class MedicationDtoToStringTest {

	@Test
	@DisplayName("요청 · 응답 객체의 toString에는 별칭(약 이름)이 들어가지 않는다")
	void noLabels() {
		var request = new MedicationController.ScheduleRequest(MedicationSlot.BEDTIME, null, List.of("혈압약"),
				RepeatType.DAILY, Set.of());
		var response = new MedicationController.ScheduleResponse(1, MedicationSlot.BEDTIME, "취침 전", null,
				List.of("혈압약"), RepeatType.DAILY, List.of());
		var log = new MedicationController.LogResponse(1, MedicationSlot.BEDTIME, "취침 전", null, List.of("혈압약"), null,
				null);

		assertThat(List.of(request.toString(), response.toString(), log.toString())).noneMatch(s -> s.contains("혈압약"));
	}

}
