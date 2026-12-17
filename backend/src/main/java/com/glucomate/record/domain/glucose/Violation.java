package com.glucomate.record.domain.glucose;

/**
 * 규칙에 맞지 않는 항목과 그 에러 코드 (API 명세의 에러 코드 목록).
 */
public record Violation(String field, String code) {

}
