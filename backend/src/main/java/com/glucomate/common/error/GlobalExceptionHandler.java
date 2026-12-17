package com.glucomate.common.error;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import com.glucomate.common.error.ErrorResponse.FieldErrorDetail;
import com.glucomate.common.trace.TraceIdFilter;

/**
 * 모든 에러를 {@link ErrorResponse}로 바꾼다.
 * <p>
 * 로그에는 code · 필드 이름 · 예외 종류만 남긴다. Spring 예외의 getMessage()에는
 * 거절된 값(혈당 수치 등)이 들어 있으므로 찍지 않는다. 5xx는 디버깅을 위해 스택 트레이스를 남기되
 * 메시지를 지운 복사본({@link RedactedException})으로 남긴다.
 */
@RestControllerAdvice
class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

	private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

	private final Map<String, ErrorCode> codesByName;

	GlobalExceptionHandler(ObjectProvider<ErrorCodes> moduleCodes) {
		// 같은 code가 두 모듈에 있으면 시작할 때 실패한다
		this.codesByName = Stream.concat(
						Stream.of(CommonErrorCode.values()),
						moduleCodes.orderedStream().flatMap(codes -> codes.codes().stream()))
				.collect(Collectors.toMap(ErrorCode::code, Function.identity()));
	}

	@ExceptionHandler(GlucomateException.class)
	ResponseEntity<Object> handleGlucomate(GlucomateException ex) {
		var errors = ex.violations().stream()
				.map(v -> new FieldErrorDetail(v.field(), v.code().code(), v.code().message()))
				.toList();
		log.info("요청 처리 실패 code={} fields={}", ex.errorCode().code(),
				errors.stream().map(FieldErrorDetail::field).toList());
		return respond(ex.errorCode(), HttpHeaders.EMPTY, errors);
	}

	@ExceptionHandler(Exception.class)
	ResponseEntity<Object> handleUnexpected(Exception ex) {
		log.error("처리하지 못한 예외", RedactedException.of(ex));
		return respond(CommonErrorCode.INTERNAL_ERROR, HttpHeaders.EMPTY, null);
	}

	@Override
	protected ResponseEntity<Object> handleMethodArgumentNotValid(
			MethodArgumentNotValidException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
		var errors = ex.getBindingResult().getFieldErrors().stream()
				.map(this::toDetail)
				.toList();
		log.warn("요청 검증 실패 fields={}", errors.stream().map(FieldErrorDetail::field).toList());
		return respond(CommonErrorCode.VALIDATION_FAILED, headers, errors);
	}

	// 위에서 따로 처리하지 않은 Spring MVC 예외 (JSON 형식 오류, 405, 415, 없는 경로 등)
	@Override
	protected ResponseEntity<Object> handleExceptionInternal(
			Exception ex, Object body, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
		var code = codeFor(status);
		if (status.is5xxServerError()) {
			log.error("요청 처리 실패 code={}", code.code(), RedactedException.of(ex));
		}
		else {
			log.warn("요청 처리 실패 code={} exception={}", code.code(), ex.getClass().getSimpleName());
		}
		return respond(code, headers, null);
	}

	private FieldErrorDetail toDetail(FieldError error) {
		// 검증 애너테이션의 message에 등록된 에러 코드를 적었으면 그 코드와 문구를 쓴다
		var code = codesByName.getOrDefault(error.getDefaultMessage(), CommonErrorCode.VALIDATION_FAILED);
		return new FieldErrorDetail(error.getField(), code.code(), code.message());
	}

	private static ErrorCode codeFor(HttpStatusCode status) {
		if (status.is5xxServerError()) {
			return CommonErrorCode.INTERNAL_ERROR;
		}
		// 표준에 없는 상태 코드면 resolve()가 null을 돌려준다
		var resolved = HttpStatus.resolve(status.value());
		if (resolved == null) {
			return CommonErrorCode.VALIDATION_FAILED;
		}
		return switch (resolved) {
			case NOT_FOUND -> CommonErrorCode.NOT_FOUND;
			case METHOD_NOT_ALLOWED -> CommonErrorCode.METHOD_NOT_ALLOWED;
			case UNSUPPORTED_MEDIA_TYPE -> CommonErrorCode.UNSUPPORTED_MEDIA_TYPE;
			default -> CommonErrorCode.VALIDATION_FAILED;
		};
	}

	private static ResponseEntity<Object> respond(ErrorCode code, HttpHeaders headers, List<FieldErrorDetail> errors) {
		var body = new ErrorResponse(code.code(), code.message(), MDC.get(TraceIdFilter.MDC_KEY), errors);
		return ResponseEntity.status(code.status()).headers(headers).body(body);
	}
}
