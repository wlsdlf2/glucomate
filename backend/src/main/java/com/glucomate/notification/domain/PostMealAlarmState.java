package com.glucomate.notification.domain;

import java.time.Instant;

/**
 * 식사 하나의 식후 측정 알림 예약 상태. 판단은 record가 끝냈으므로 받은 그대로 적용하되, 저장된 순번보다 큰 이벤트만
 * 받는다. 이벤트가 늦게 · 거꾸로 와도 최종 상태가 유지된다.
 *
 * @param alarmAt 알림 시각. null이면 예약 없음
 * @param sequence 마지막으로 적용한 순번 (식사마다 1부터)
 */
public record PostMealAlarmState(Instant alarmAt, long sequence) {

	/** 아직 아무 이벤트도 받지 않은 상태 */
	public static final PostMealAlarmState NONE = new PostMealAlarmState(null, 0);

	/** 받은 순번이 저장된 순번보다 크면 받은 상태, 같거나 작으면 지금 상태 그대로 */
	public PostMealAlarmState receive(Instant receivedAlarmAt, long receivedSequence) {
		return receivedSequence > sequence ? new PostMealAlarmState(receivedAlarmAt, receivedSequence) : this;
	}

	public boolean scheduled() {
		return alarmAt != null;
	}

}
