package com.glucomate.record.domain.glucose;

/**
 * 규칙에 맞지 않는 항목과 위반 종류.
 */
public record Violation(String field, GlucoseRule rule) {

}
