package com.glucomate.user;

/** 필수 동의를 처음으로 모두 마쳤다 (한 사용자에 한 번). 시작 선물은 온보딩 완료({@link OnboardingCompleted})로 옮김 */
public record RequiredConsentsCompleted(long userId) {
}
