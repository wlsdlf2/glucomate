package com.glucomate.record.domain.query;

/** 기록 목록 조회 조건 위반 종류 */
public enum QueryRule {

	/** to가 from보다 뒤가 아님 (공복 조회는 앞임) */
	PERIOD_INVALID,

	/** 기간이 상한보다 김 (공복 조회) */
	PERIOD_TOO_LONG,

	/** size가 1~최대 밖 */
	SIZE_OUT_OF_RANGE,

	/** 커서 형식이 틀림 */
	CURSOR_INVALID,

	/** 다음 날 00:00을 만들 수 없는 날짜 (표현할 수 있는 마지막 날짜) */
	DATE_OUT_OF_RANGE

}
