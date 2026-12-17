package com.glucomate.record.domain.glucose;

/**
 * 혈당 저장 응답의 안내 코드. 서버는 코드만 내려주고 안내 문구는 앱이 가진다 (의료 검토 후 확정).
 */
public enum SafetyNotice {

	/** 낮은 수치: 앱이 안내 화면을 띄운다 */
	LOW_GLUCOSE,

	/** 매우 높은 수치: 앱이 재측정 · 의료진 상담 안내를 띄운다 */
	VERY_HIGH_GLUCOSE

}
