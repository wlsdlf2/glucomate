package com.glucomate.notification.push;

import com.glucomate.notification.domain.PushMessage;
import com.glucomate.notification.domain.PushResult;

/** 기기 하나로 알림을 보낸다. 실패해도 예외를 던지지 않고 결과로 알린다 */
public interface PushSender {

	PushResult send(String token, PushMessage message);

}
