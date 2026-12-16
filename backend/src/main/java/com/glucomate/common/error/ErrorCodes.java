package com.glucomate.common.error;

import java.util.List;

/**
 * 모듈이 자기 에러 코드를 등록하는 빈. 검증 애너테이션의 message에 적은 코드를 찾을 때 쓴다.
 *
 * <pre>
 * &#64;Bean
 * ErrorCodes recordErrorCodes() {
 *     return ErrorCodes.of(RecordErrorCode.values());
 * }
 * </pre>
 */
public record ErrorCodes(List<ErrorCode> codes) {

	public static ErrorCodes of(ErrorCode... codes) {
		return new ErrorCodes(List.of(codes));
	}
}
