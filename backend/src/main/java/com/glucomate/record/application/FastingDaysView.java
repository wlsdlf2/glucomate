package com.glucomate.record.application;

import java.util.List;

/**
 * 일별 공복 조회 응답. 공복 기록이 없는 날은 days에 없고, 기록이 하나도 없으면 평균 · 비율은 null.
 *
 * @param target 비율을 계산한 지금 프로필의 공복 목표 범위
 */
public record FastingDaysView(List<FastingDayView> days, Integer averageMgDl, Integer inRangePercent,
		Target target) {

	public record Target(int min, int max) {
	}

}
