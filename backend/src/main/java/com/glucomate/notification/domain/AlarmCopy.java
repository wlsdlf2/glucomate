package com.glucomate.notification.domain;

import java.util.Map;

/**
 * 알림 문구. 혈당 수치 · 약 이름 · 메모를 넣지 않고 끼니 · 시점 이름만 쓴다. 판단 · 지시 표현(복용 지시, 위험해요 등)을 쓰지 않는다.
 */
public final class AlarmCopy {

	private static final Map<String, String> MEALS = Map.of("BREAKFAST", "아침", "LUNCH", "점심", "DINNER", "저녁",
			"SNACK", "간식");

	private AlarmCopy() {
	}

	public static PushMessage message(Alarm alarm) {
		var slotLabel = alarm.slotLabel() == null ? "오늘" : alarm.slotLabel();
		var meal = alarm.mealType() == null ? null : MEALS.get(alarm.mealType());
		var base = switch (alarm.type()) {
			case FASTING -> PushMessage.of(AlarmType.FASTING, "공복 혈당 잴 시간이에요", "일어나서 잰 공복 혈당을 적어 볼까요?");
			case POST_MEAL -> PushMessage.of(AlarmType.POST_MEAL, "식후 혈당 잴 시간이에요",
					(meal == null ? "식사" : meal) + " 뒤 혈당을 적어 볼까요?");
			case MEAL_CHECK -> PushMessage.of(AlarmType.MEAL_CHECK, meal + " 드셨어요?", "탄수화물 양만 골라도 기록돼요");
			case MEDICATION -> PushMessage.of(AlarmType.MEDICATION, "등록한 " + slotLabel + " 복약 시간이에요",
					"드셨으면 '먹었어요'를 눌러 주세요");
			case MISSION -> PushMessage.of(AlarmType.MISSION, "이번 주 실험이 있는 " + meal + "이에요",
					meal + "을 적을 때 '실험에 넣기'를 체크해 주세요");
			case REENGAGE -> alarm.gapStage() == RecordGap.Stage.WEEKLY_NUDGE
					? PushMessage.of(AlarmType.REENGAGE, "다시 시작해 볼까요?", "한 끼만 기록해도 괜찮아요")
					: PushMessage.of(AlarmType.REENGAGE, "오늘 한 끼만 적어 볼까요?", "기록이 쌓이면 나에게 맞는 인사이트가 열려요");
			default -> PushMessage.of(alarm.type(), "글루코메이트", "오늘 기록을 이어 가 볼까요?");
		};
		return base.with("mealType", alarm.mealType())
			.with("mealRecordId", alarm.mealRecordId())
			.with("scheduleId", alarm.scheduleId())
			.with("dedupKey", alarm.key());
	}

}
