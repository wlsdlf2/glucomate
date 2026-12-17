package com.glucomate.record.domain.exercise;

/**
 * 운동 기록 입력 규칙의 위반 종류. API 에러 코드로는 서비스가 바꾼다.
 */
public enum ExerciseRule {

	/** 시각이 서버 시각 + 허용 오차보다 미래 */
	IN_FUTURE,

	/** 운동 시간이 허용 범위 밖 */
	DURATION_OUT_OF_RANGE

}
