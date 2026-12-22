package com.glucomate.user;

/**
 * 사용자가 탈퇴한다. 모든 모듈은 이 이벤트를 {@code @EventListener}로 <b>같은 트랜잭션에서</b> 받아 그 사용자의 데이터를 지운다. 비동기로
 * 받으면 일부만 지워진 채 남을 수 있어 {@code @ApplicationModuleListener}를 쓰지 않는다. 사용자 행은 모든 처리가 끝난 뒤 지워진다.
 */
public record UserWithdrawn(long userId) {

}
