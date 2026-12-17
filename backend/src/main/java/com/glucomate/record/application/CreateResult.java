package com.glucomate.record.application;

/**
 * 생성 결과. created가 false면 같은 clientRequestId의 기존 기록 (응답 200).
 */
public record CreateResult<T>(T view, boolean created) {

}
