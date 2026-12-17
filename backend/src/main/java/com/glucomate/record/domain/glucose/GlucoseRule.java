package com.glucomate.record.domain.glucose;

/**
 * 혈당 기록 입력 규칙의 위반 종류. API 에러 코드로는 서비스가 바꾼다.
 */
public enum GlucoseRule {

	/** 수치가 입력 범위(20~600) 밖 */
	VALUE_OUT_OF_RANGE,

	/** 시각이 서버 시각 + 허용 오차보다 미래 */
	IN_FUTURE,

	/** 메모가 최대 글자 수를 넘음 */
	MEMO_TOO_LONG

}
