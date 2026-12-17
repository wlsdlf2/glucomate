package com.glucomate.common.error;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.security.autoconfigure.SecurityAutoConfiguration;
import org.springframework.boot.security.autoconfigure.web.servlet.ServletWebSecurityAutoConfiguration;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.RequestBuilder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.glucomate.common.trace.TraceIdFilter;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

// 보안(인증)과 무관한 동작을 보는 테스트라 보안 자동 설정을 뺀다. 인증은 common.security 테스트가 맡는다
@WebMvcTest(controllers = GlobalExceptionHandlerTest.ErrorProbeController.class,
		excludeAutoConfiguration = { SecurityAutoConfiguration.class, ServletWebSecurityAutoConfiguration.class })
// 테스트 클래스 안의 클래스는 스캔에서 빠지므로 직접 등록한다
@Import({ GlobalExceptionHandlerTest.ErrorProbeController.class, GlobalExceptionHandlerTest.ProbeErrorCodes.class })
@ExtendWith(OutputCaptureExtension.class)
@DisplayName("에러 응답")
class GlobalExceptionHandlerTest {

	// 실제 API에서 쓰지 않을, 눈에 띄는 값. 응답 · 로그에 이 값이 나오면 안 된다.
	// traceId(16진수 32자리) · 시각 · PID에 우연히 들어갈 수 없을 만큼 길게 둔다 ("777"은 traceId와 겹쳐 가끔 실패했다)
	static final String REJECTED_GLUCOSE = "9876543";

	@Autowired
	MockMvc mockMvc;

	@Nested
	@DisplayName("검증 실패")
	class Validation {

		@Test
		@DisplayName("검증에 실패하면 400 VALIDATION_FAILED와 필드별 errors를 돌려준다")
		void returnsValidationFailedWithFieldErrors() throws Exception {
			mockMvc.perform(postGlucose("{\"valueMgDl\": " + REJECTED_GLUCOSE + "}"))
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
					.andExpect(jsonPath("$.message").value("입력값을 확인해 주세요."))
					.andExpect(jsonPath("$.traceId").isNotEmpty())
					.andExpect(jsonPath("$.errors[0].field").value("valueMgDl"));
		}

		@Test
		@DisplayName("필드 에러 코드는 검증 애너테이션에 적은 코드와 그 문구를 쓴다")
		void usesErrorCodeFromConstraintMessage() throws Exception {
			mockMvc.perform(postGlucose("{\"valueMgDl\": " + REJECTED_GLUCOSE + "}"))
					.andExpect(jsonPath("$.errors[0].code").value("GLUCOSE_VALUE_OUT_OF_RANGE"))
					.andExpect(jsonPath("$.errors[0].message").value("혈당 수치는 20~600 사이여야 합니다."));
		}

		@Test
		@DisplayName("등록되지 않은 검증 메시지는 VALIDATION_FAILED로 바꾼다")
		void unknownConstraintMessageBecomesValidationFailed() throws Exception {
			mockMvc.perform(postGlucose("{}"))
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.errors[0].field").value("valueMgDl"))
					.andExpect(jsonPath("$.errors[0].code").value("VALIDATION_FAILED"))
					.andExpect(jsonPath("$.errors[0].message").value("입력값을 확인해 주세요."));
		}
	}

	@Nested
	@DisplayName("건강정보 보호")
	class HealthData {

		@Test
		@DisplayName("응답 본문에 거절된 혈당 수치가 들어가지 않는다")
		void responseDoesNotContainRejectedValue() throws Exception {
			var body = mockMvc.perform(postGlucose("{\"valueMgDl\": " + REJECTED_GLUCOSE + "}"))
					.andExpect(status().isBadRequest())
					.andReturn().getResponse().getContentAsString();

			assertThat(body).doesNotContain(REJECTED_GLUCOSE);
		}

		@Test
		@DisplayName("검증 실패 로그에 거절된 값이 남지 않는다")
		void logDoesNotContainRejectedValue(CapturedOutput output) throws Exception {
			mockMvc.perform(postGlucose("{\"valueMgDl\": " + REJECTED_GLUCOSE + "}"))
					.andExpect(status().isBadRequest());

			assertThat(output).doesNotContain(REJECTED_GLUCOSE);
		}
	}

	@Nested
	@DisplayName("요청 형식")
	class RequestFormat {

		@Test
		@DisplayName("JSON 형식이 잘못되면 400 VALIDATION_FAILED를 돌려주고 본문 내용은 응답에 넣지 않는다")
		void malformedJson() throws Exception {
			var body = mockMvc.perform(postGlucose("{\"valueMgDl\": " + REJECTED_GLUCOSE + ","))
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
					.andExpect(jsonPath("$.errors").doesNotExist())
					.andReturn().getResponse().getContentAsString();

			assertThat(body).doesNotContain(REJECTED_GLUCOSE);
		}

		@Test
		@DisplayName("필수 파라미터가 없으면 400 VALIDATION_FAILED를 돌려준다")
		void missingRequestParameter() throws Exception {
			mockMvc.perform(get("/test/required"))
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
		}

		@Test
		@DisplayName("허용되지 않은 메서드는 405 METHOD_NOT_ALLOWED를 돌려준다")
		void methodNotAllowed() throws Exception {
			mockMvc.perform(post("/test/boom"))
					.andExpect(status().isMethodNotAllowed())
					.andExpect(jsonPath("$.code").value("METHOD_NOT_ALLOWED"));
		}

		@Test
		@DisplayName("지원하지 않는 Content-Type은 415 UNSUPPORTED_MEDIA_TYPE을 돌려준다")
		void unsupportedMediaType() throws Exception {
			mockMvc.perform(post("/test/glucose").contentType(MediaType.TEXT_PLAIN).content("120"))
					.andExpect(status().isUnsupportedMediaType())
					.andExpect(jsonPath("$.code").value("UNSUPPORTED_MEDIA_TYPE"));
		}
	}

	@Nested
	@DisplayName("404")
	class NotFound {

		@Test
		@DisplayName("없는 경로는 404 NOT_FOUND를 돌려준다")
		void unknownPath() throws Exception {
			mockMvc.perform(get("/test/no-such-path"))
					.andExpect(status().isNotFound())
					.andExpect(jsonPath("$.code").value("NOT_FOUND"));
		}

		@Test
		@DisplayName("GlucomateException(NOT_FOUND)은 404 NOT_FOUND와 그 코드의 문구를 돌려준다")
		void glucomateException() throws Exception {
			mockMvc.perform(get("/test/not-found"))
					.andExpect(status().isNotFound())
					.andExpect(jsonPath("$.code").value("NOT_FOUND"))
					.andExpect(jsonPath("$.message").value("요청한 정보를 찾을 수 없어요."));
		}
	}

	@Nested
	@DisplayName("예상하지 못한 예외")
	class Unexpected {

		@Test
		@DisplayName("500 INTERNAL_ERROR를 돌려주고 예외 메시지는 응답에 넣지 않는다")
		void hidesExceptionMessage() throws Exception {
			var body = mockMvc.perform(get("/test/boom"))
					.andExpect(status().isInternalServerError())
					.andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
					.andExpect(jsonPath("$.message").value("일시적인 문제가 생겼어요. 잠시 후 다시 시도해 주세요."))
					.andReturn().getResponse().getContentAsString();

			assertThat(body).doesNotContain(ErrorProbeController.INTERNAL_DETAIL);
		}

		@Test
		@DisplayName("에러 응답의 traceId는 X-Trace-Id 헤더와 같다")
		void traceIdMatchesHeader() throws Exception {
			var response = mockMvc.perform(get("/test/boom")).andReturn().getResponse();

			assertThat(response.getContentAsString())
					.contains("\"traceId\":\"" + response.getHeader(TraceIdFilter.HEADER) + "\"");
		}

		@Test
		@DisplayName("서버 로그에는 traceId와 함께 예외가 남는다")
		void logsWithTraceId(CapturedOutput output) throws Exception {
			var result = mockMvc.perform(get("/test/boom")).andReturn();
			var traceId = result.getResponse().getHeader(TraceIdFilter.HEADER);

			assertThat(traceId).isNotNull();
			assertThat(output).containsPattern("\\[" + traceId + "\\][\\s\\S]*IllegalStateException");
		}

		// 예외 메시지에는 DB 제약 위반 행처럼 혈당 수치 · 메모가 들어갈 수 있다
		@Test
		@DisplayName("예외 메시지는 로그에 남지 않는다")
		void logDoesNotContainExceptionMessage(CapturedOutput output) throws Exception {
			mockMvc.perform(get("/test/boom")).andExpect(status().isInternalServerError());

			assertThat(output).doesNotContain(ErrorProbeController.INTERNAL_DETAIL);
		}

		@Test
		@DisplayName("원인 예외(cause)의 메시지도 로그에 남지 않는다")
		void logDoesNotContainCauseMessage(CapturedOutput output) throws Exception {
			mockMvc.perform(get("/test/boom")).andExpect(status().isInternalServerError());

			assertThat(output).doesNotContain(ErrorProbeController.CAUSE_DETAIL);
		}

		@Test
		@DisplayName("로그에는 예외 종류와 발생 위치가 남는다")
		void logKeepsExceptionTypeAndStackTrace(CapturedOutput output) throws Exception {
			mockMvc.perform(get("/test/boom")).andExpect(status().isInternalServerError());

			assertThat(output)
					.contains("java.lang.IllegalStateException")
					.contains("java.lang.IllegalArgumentException")
					.contains("ErrorProbeController.boom");
		}

		@Test
		@DisplayName("Spring MVC의 5xx 예외도 500 INTERNAL_ERROR를 돌려주고 예외 메시지는 로그에 남지 않는다")
		void springServerErrorHidesMessage(CapturedOutput output) throws Exception {
			mockMvc.perform(get("/test/missing-path-variable/1"))
					.andExpect(status().isInternalServerError())
					.andExpect(jsonPath("$.code").value("INTERNAL_ERROR"));

			assertThat(output)
					.contains("MissingPathVariableException")
					.doesNotContain("Required URI template variable");
		}
	}

	static RequestBuilder postGlucose(String json) {
		return post("/test/glucose").contentType(MediaType.APPLICATION_JSON).content(json);
	}

	record GlucoseProbeRequest(
			@NotNull
			@Min(value = 20, message = "GLUCOSE_VALUE_OUT_OF_RANGE")
			@Max(value = 600, message = "GLUCOSE_VALUE_OUT_OF_RANGE")
			Integer valueMgDl) {
	}

	// @TestComponent: 전체 앱 테스트(@SpringBootTest)의 컴포넌트 스캔에 섞이지 않게 한다
	@TestComponent
	@RestController
	static class ErrorProbeController {

		static final String INTERNAL_DETAIL = "Failing row contains (1, " + REJECTED_GLUCOSE + ")";
		static final String CAUSE_DETAIL = "memo=probe-memo-text";

		@PostMapping("/test/glucose")
		void glucose(@Valid @RequestBody GlucoseProbeRequest request) {
		}

		@GetMapping("/test/required")
		void required(@RequestParam String name) {
		}

		@GetMapping("/test/not-found")
		void notFound() {
			throw new GlucomateException(CommonErrorCode.NOT_FOUND);
		}

		// 경로 변수 이름이 맞지 않아 Spring이 MissingPathVariableException(500)을 던진다
		@GetMapping("/test/missing-path-variable/{id}")
		void missingPathVariable(@PathVariable("other") String other) {
		}

		@GetMapping("/test/boom")
		void boom() {
			throw new IllegalStateException(INTERNAL_DETAIL, new IllegalArgumentException(CAUSE_DETAIL));
		}
	}

	// 모듈이 자기 에러 코드를 등록하는 방식 그대로 (실제 혈당 코드는 기록 기능에서 record 모듈에 둔다)
	enum ProbeErrorCode implements ErrorCode {

		GLUCOSE_VALUE_OUT_OF_RANGE(HttpStatus.BAD_REQUEST, "혈당 수치는 20~600 사이여야 합니다.");

		private final HttpStatus status;
		private final String message;

		ProbeErrorCode(HttpStatus status, String message) {
			this.status = status;
			this.message = message;
		}

		@Override
		public HttpStatus status() {
			return status;
		}

		@Override
		public String message() {
			return message;
		}
	}

	@TestConfiguration(proxyBeanMethods = false)
	static class ProbeErrorCodes {

		@Bean
		ErrorCodes probeErrorCodes() {
			return ErrorCodes.of(ProbeErrorCode.values());
		}
	}
}
