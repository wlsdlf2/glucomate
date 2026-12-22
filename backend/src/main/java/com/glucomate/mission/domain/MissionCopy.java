package com.glucomate.mission.domain;

/**
 * 실험 제목 · 결과 문구 (질문형 · 관찰 표현만). 제목은 AI로 다듬을 수 있고, 실패하면 이 문구를 쓴다.
 */
public class MissionCopy {

	private final MissionSettings settings;

	public MissionCopy(MissionSettings settings) {
		this.settings = settings;
	}

	public String title(MissionTarget target) {
		return switch (target.template()) {
			case M01 -> meal(target, "식사") + " 탄수화물을 한 단계 줄이면 내 혈당은 어떨까?";
			case M02 -> afterMeal(target) + " " + settings.walkSuggestedMinutes() + "분 걸으면 내 혈당은 어떨까?";
			case M03 -> target.label() + " 대신 다른 메뉴를 먹으면 내 혈당은 어떨까?";
			case M04 -> afterMeal(target) + " " + duration(settings.postMealTargetMinutes()) + " 뒤 혈당을 재 보면 어떨까?";
			case M05 -> target.label() + "에 혈당을 한 번 더 재 보면 어떨까?";
			case M06 -> "일어나서 공복 혈당을 재 보면 어떨까?";
			case M07 -> MissionTarget.DINNER_TIME.equals(target.key())
					? "저녁을 " + settings.earlyDinnerCutoffHour() + "시 전에 끝내면 다음 날 공복 혈당은 어떨까?"
					: "저녁 탄수화물을 줄이면 다음 날 공복 혈당은 어떨까?";
		};
	}

	/** AI에 보낼 제목 틀: 대상 이름(정한 끼니 · 메뉴 · 시간대)을 {대상}으로 비운다 */
	public TitleFrame titleFrame(MissionTarget target) {
		var title = title(target);
		String value = switch (target.template()) {
			case M03, M05 -> target.label();
			case M01, M02, M04 -> target.mealType() == null ? null : target.mealType().label();
			default -> null;
		};
		if (value == null || !title.contains(value)) {
			return new TitleFrame(title, null);
		}
		return new TitleFrame(title.replaceFirst(java.util.regex.Pattern.quote(value), TitleFrame.PLACEHOLDER), value);
	}

	/** 기록 습관 실험을 고른 이유 */
	public String habitReason() {
		return "기록이 쌓이면 내 기록에 맞춘 실험을 골라 드려요";
	}

	/** 비교한 실험의 결과 한 줄 */
	public String resultMessage(MissionTarget target, Verdict verdict, int diff) {
		if (verdict == Verdict.NOT_ENOUGH_DATA) {
			return "아직 차이를 말하기 어려워요";
		}
		var phrase = actionPhrase(target);
		boolean fasting = target.template().comparison() == MissionTemplate.Comparison.FASTING;
		return switch (verdict) {
			case IMPROVED -> fasting ? phrase + ", 공복 혈당이 평소보다 평균 " + diff + " 낮았어요"
					: phrase + ", 평소보다 평균 " + diff + " 덜 올랐어요";
			case HIGHER -> fasting ? phrase + ", 공복 혈당이 평소보다 평균 " + diff + " 높았어요"
					: phrase + ", 평소보다 평균 " + diff + " 더 올랐어요";
			default -> fasting ? phrase + ", 공복 혈당이 평소와 큰 차이는 없었어요" : phrase + ", 평소와 큰 차이는 없었어요";
		};
	}

	/** 기록 습관 실험의 결과 한 줄 */
	public String habitMessage(MissionTarget target, int days) {
		return switch (target.template()) {
			case M04 -> "식후 " + duration(settings.postMealTargetMinutes()) + " 혈당을 " + days + "번 쟀어요";
			case M05 -> target.label() + "에 혈당을 " + days + "번 쟀어요";
			default -> "일어나서 공복 혈당을 " + days + "번 쟀어요";
		};
	}

	private static String actionPhrase(MissionTarget target) {
		return switch (target.template()) {
			case M01 -> "탄수화물을 줄인 날";
			case M02 -> "식후에 걸은 날";
			case M03 -> "다른 메뉴를 먹은 날";
			case M07 -> MissionTarget.DINNER_TIME.equals(target.key()) ? "저녁을 일찍 끝낸 다음 날" : "저녁 탄수화물을 줄인 다음 날";
			default -> "실험한 날";
		};
	}

	/** 60분 단위면 "2시간", 아니면 "90분" */
	private static String duration(int minutes) {
		return minutes % 60 == 0 ? minutes / 60 + "시간" : minutes + "분";
	}

	private static String meal(MissionTarget target, String fallback) {
		return target.mealType() == null ? fallback : target.mealType().label();
	}

	private static String afterMeal(MissionTarget target) {
		return target.mealType() == null ? "식사하고" : target.mealType().label() + " 먹고";
	}

}
