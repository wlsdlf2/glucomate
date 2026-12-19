package com.glucomate.notification.domain;

/** 기기 하나로 보낸 결과. UNREGISTERED면 그 토큰을 지운다 */
public enum PushResult {

	SENT, UNREGISTERED, FAILED

}
