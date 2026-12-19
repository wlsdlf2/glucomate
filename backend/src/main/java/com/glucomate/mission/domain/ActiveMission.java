package com.glucomate.mission.domain;

import java.time.Instant;

/**
 * 진행 중이거나 끝난 실험 하나 (판정에 필요한 값).
 *
 * @param usualCarbs 시작 때 계산한 평소 탄수 정도 (M-01), 모르면 null
 * @param startsAt 수락한 시각: 이 시각 전 기록은 수행으로 세지 않고, 그 전 30일이 기준선
 */
public record ActiveMission(long id, MissionTarget target, CarbsLevel usualCarbs, Instant startsAt,
		MissionPeriod period, int targetCount) {
}
