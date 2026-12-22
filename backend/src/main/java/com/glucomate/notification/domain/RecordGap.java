package com.glucomate.notification.domain;

/**
 * 기록 공백 단계 (`reengage.stage-days`, 기능 명세 F-07): 마지막 기록 후 일 수로 평소 알림 · 하루 1번 상기 · 주 1번 · 중단을 고른다.
 *
 * @param dailyFrom 이 날부터 평소 알림 대신 하루 1번 상기 (3)
 * @param weeklyFrom 이 날부터 주 1번 (8)
 * @param pauseFrom 이 날부터 중단 (29)
 * @param weeklyEveryDays 주 1번 단계에서 며칠마다 (7)
 */
public record RecordGap(int dailyFrom, int weeklyFrom, int pauseFrom, int weeklyEveryDays) {

	public enum Stage {

		NORMAL, DAILY_NUDGE, WEEKLY_NUDGE, PAUSED

	}

	public RecordGap {
		if (dailyFrom < 1 || weeklyFrom <= dailyFrom || pauseFrom <= weeklyFrom || weeklyEveryDays < 1) {
			throw new IllegalArgumentException("invalid reengage stage days");
		}
	}

	public Stage stageOf(int daysSinceRecord) {
		if (daysSinceRecord >= pauseFrom) {
			return Stage.PAUSED;
		}
		if (daysSinceRecord >= weeklyFrom) {
			return Stage.WEEKLY_NUDGE;
		}
		return daysSinceRecord >= dailyFrom ? Stage.DAILY_NUDGE : Stage.NORMAL;
	}

	/** 이만큼 쉬고 돌아오면 복귀 환영 화면을 보이는지 (S14) */
	public boolean welcomesBack(int daysSinceRecord) {
		return daysSinceRecord >= weeklyFrom;
	}

	/** 그날 다시 시작 알림을 보내는지 */
	public boolean nudgesOn(int daysSinceRecord) {
		return switch (stageOf(daysSinceRecord)) {
			case DAILY_NUDGE -> true;
			case WEEKLY_NUDGE -> (daysSinceRecord - weeklyFrom) % weeklyEveryDays == 0;
			default -> false;
		};
	}

}
