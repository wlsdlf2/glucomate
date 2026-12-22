package com.glucomate.notification.domain;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * 자동 빈도 조절 규칙 (`glucomate.alarm.*`, 기능 명세 F-07).
 *
 * @param ignoreStreak 연속 무응답이 이만큼이면 한 단계 줄임
 * @param ignoreAfter 보낸 지 이만큼 지나야 무응답으로 셈
 * @param halfEveryDays HALF는 며칠에 한 번
 * @param weeklyEveryDays WEEKLY는 며칠에 한 번
 */
public record FrequencyRules(int ignoreStreak, Duration ignoreAfter, int halfEveryDays, int weeklyEveryDays) {

	public FrequencyRules {
		if (ignoreStreak < 1 || ignoreAfter.isNegative() || halfEveryDays < 2 || weeklyEveryDays <= halfEveryDays) {
			throw new IllegalArgumentException("invalid frequency rules");
		}
	}

	/** 보낸 알림 하나. answered는 알림을 눌렀거나 알림이 가리킨 기록을 그날 남김 */
	public record Sent(Instant sentAt, boolean answered) {
	}

	/** 최근 것부터 이어지는 무응답 수. 아직 {@link #ignoreAfter}가 안 지난 알림은 응답했을 때만 본다 */
	public int ignoredInARow(List<Sent> newestFirst, Instant now) {
		int ignored = 0;
		for (var alarm : newestFirst) {
			if (alarm.answered()) {
				break;
			}
			if (!alarm.sentAt().isAfter(now.minus(ignoreAfter))) {
				ignored++;
			}
		}
		return ignored;
	}

	/** 지난 조절 뒤에 보낸 알림(최근 것부터)으로 정한 다음 단계 */
	public FrequencyLevel next(FrequencyLevel level, List<Sent> newestFirst, Instant now) {
		if (level != FrequencyLevel.FULL && newestFirst.stream().anyMatch(Sent::answered)) {
			return level.afterAnswered();
		}
		return level.afterIgnored(ignoredInARow(newestFirst, now), ignoreStreak);
	}

	public boolean sendsOn(FrequencyLevel level, LocalDate adjustedOn, LocalDate today) {
		int everyDays = switch (level) {
			case FULL -> 1;
			case HALF -> halfEveryDays;
			case WEEKLY -> weeklyEveryDays;
		};
		return ChronoUnit.DAYS.between(adjustedOn, today) % everyDays == 0;
	}

}
