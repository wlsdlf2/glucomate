package com.glucomate.medication.domain;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * 복약 일정 하나의 내용. 별칭은 약 이름일 수 있어 로그 · 예외 메시지에 넣지 않는다 (toString에서도 뺀다).
 *
 * @param customTime CUSTOM일 때 시각
 * @param daysOfWeek DAYS_OF_WEEK · WEEKLY일 때 요일
 */
public record ScheduleSpec(MedicationSlot slot, LocalTime customTime, List<String> labels, RepeatType repeat,
		Set<DayOfWeek> daysOfWeek) {

	public ScheduleSpec {
		labels = labels == null ? List.of() : List.copyOf(labels);
		daysOfWeek = daysOfWeek == null ? Set.of() : Set.copyOf(daysOfWeek);
	}

	/** 그날 해당하는지 */
	public boolean dueOn(LocalDate date) {
		return repeat == RepeatType.DAILY || daysOfWeek.contains(date.getDayOfWeek());
	}

	/** 같은 자리(시점, 직접 시각이면 시각까지)인지: 자리마다 활성 일정은 하나 */
	public boolean sameSlot(ScheduleSpec other) {
		return slot == other.slot && (slot != MedicationSlot.CUSTOM || Objects.equals(customTime, other.customTime));
	}

	/** 별칭 앞뒤 공백을 지운 내용 */
	public ScheduleSpec normalized() {
		return new ScheduleSpec(slot, customTime, labels.stream().map(String::strip).toList(), repeat, daysOfWeek);
	}

	@Override
	public String toString() {
		return "ScheduleSpec[slot=" + slot + ", repeat=" + repeat + ", labels=" + labels.size() + "]";
	}

}
