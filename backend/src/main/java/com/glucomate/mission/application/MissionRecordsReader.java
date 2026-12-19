package com.glucomate.mission.application;

import java.time.Instant;

import org.springframework.stereotype.Component;

import com.glucomate.mission.domain.CarbsLevel;
import com.glucomate.mission.domain.MealKind;
import com.glucomate.mission.domain.MissionRecords;
import com.glucomate.record.RecordReadService;

/** record 공개 서비스의 기록을 판정용 값으로 바꾼다 */
@Component
class MissionRecordsReader {

	private final RecordReadService records;

	MissionRecordsReader(RecordReadService records) {
		this.records = records;
	}

	/** 기간 [from, to)의 기록 */
	MissionRecords read(long userId, Instant from, Instant to) {
		var input = records.missionInput(userId, from, to);
		return new MissionRecords(
				input.meals()
					.stream()
					.map(m -> new MissionRecords.Meal(m.id(), MealKind.valueOf(m.mealType()), m.eatenAt(),
							m.carbsLevel() == null ? null : CarbsLevel.valueOf(m.carbsLevel()), m.favoriteMenuId(),
							m.menuText(), m.missionId()))
					.toList(),
				input.pairs()
					.stream()
					.map(p -> new MissionRecords.Pair(p.mealId(), p.beforeMgDl(), p.afterMgDl(), p.riseMgDl()))
					.toList(),
				input.readings()
					.stream()
					.map(r -> new MissionRecords.Reading(r.id(), r.measuredAt(), r.valueMgDl()))
					.toList(),
				input.fastingDays()
					.stream()
					.map(f -> new MissionRecords.FastingDay(f.date(), f.valueMgDl(), f.measuredAt(), f.recordId()))
					.toList(),
				input.exercises().stream().map(e -> new MissionRecords.Exercise(e.id(), e.startedAt())).toList());
	}

}
