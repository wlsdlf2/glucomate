package com.glucomate.record.domain.meal;

/**
 * 식사 기록 입력 규칙의 위반 종류. API 에러 코드로는 서비스가 바꾼다.
 */
public enum MealRule {

	/** 시각이 서버 시각 + 허용 오차보다 미래 */
	IN_FUTURE,

	/** 메뉴가 최대 글자 수를 넘음 */
	MENU_TOO_LONG,

	/** 탄수화물 g가 0 ~ 최댓값 밖 */
	CARBS_OUT_OF_RANGE,

	/** 탄수화물 g와 레벨을 함께 보냄 (둘 중 하나만) */
	CARBS_BOTH_GIVEN

}
