/**
 * 별사탕 원장 · 상점 · 방. 기록 · 복약 · 실험 모듈은 이벤트로만 받고, 사용자 타임존 · 측정 빈도만 user 공개 서비스로 읽는다.
 * 혈당 수치를 보지 않는다.
 */
@ApplicationModule(displayName = "별사탕 보상")
package com.glucomate.reward;

import org.springframework.modulith.ApplicationModule;
