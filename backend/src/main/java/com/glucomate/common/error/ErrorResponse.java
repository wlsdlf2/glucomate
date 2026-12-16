package com.glucomate.common.error;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * 모든 에러 응답의 형식.
 *
 * @param errors 검증 실패일 때만 필드별 상세. 없으면 JSON에서 생략
 */
public record ErrorResponse(
		String code,
		String message,
		String traceId,
		@JsonInclude(JsonInclude.Include.NON_EMPTY) List<FieldErrorDetail> errors) {

	public record FieldErrorDetail(String field, String code, String message) {
	}
}
