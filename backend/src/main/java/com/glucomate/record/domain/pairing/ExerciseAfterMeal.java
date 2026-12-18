package com.glucomate.record.domain.pairing;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

/**
 * 식후 운동 여부: 식사 시각부터 window 안(양 끝 포함)에 시작한 운동이 있는지. 식사 전에 시작한 운동은 보지 않는다.
 * 페어링과 같이 초 단위까지 비교한다. Spring · DB에 의존하지 않는다.
 *
 * @param window 설정값 표의 glucomate.exercise.after-meal-window-minutes
 */
public record ExerciseAfterMeal(Duration window) {

	public boolean exists(Instant eatenAt, List<Instant> exerciseStarts) {
		return exerciseStarts.stream().map(start -> Duration.between(eatenAt, start)).anyMatch(this::isInWindow);
	}

	/** 운동 쪽에서 본 식후 운동 여부: 운동 시작 전 window 안(양 끝 포함)에 먹은 식사가 있는지. 운동 뒤의 식사는 보지 않는다 */
	public boolean followsMeal(Instant exerciseStart, List<Instant> eatenAts) {
		return eatenAts.stream().map(eatenAt -> Duration.between(eatenAt, exerciseStart)).anyMatch(this::isInWindow);
	}

	private boolean isInWindow(Duration elapsed) {
		return !elapsed.isNegative() && elapsed.compareTo(window) <= 0;
	}

}
