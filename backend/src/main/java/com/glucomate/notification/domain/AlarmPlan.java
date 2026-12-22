package com.glucomate.notification.domain;

import java.util.List;

/** 이번 회차에 보낼 알림과 하루 상한으로 건너뛸 알림 */
public record AlarmPlan(List<Alarm> send, List<Alarm> skipped) {
}
