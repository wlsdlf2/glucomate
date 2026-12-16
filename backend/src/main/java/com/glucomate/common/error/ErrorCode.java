package com.glucomate.common.error;

import org.springframework.http.HttpStatus;

/**
 * 에러 코드. 공통 코드는 {@link CommonErrorCode}, 영역별 코드는 각 모듈이 enum으로 구현하고
 * {@link ErrorCodes} 빈으로 등록한다.
 * <p>
 * code는 UPPER_SNAKE_CASE이고 한 번 정하면 바꾸지 않는다 (앱이 code로 분기한다).
 * message는 사용자에게 보여도 되는 한국어이고, 건강정보 · 내부 구현을 넣지 않는다.
 */
public interface ErrorCode {

	String name();

	HttpStatus status();

	String message();

	default String code() {
		return name();
	}
}
