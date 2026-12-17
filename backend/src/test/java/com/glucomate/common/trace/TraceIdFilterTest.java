package com.glucomate.common.trace;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.boot.security.autoconfigure.SecurityAutoConfiguration;
import org.springframework.boot.security.autoconfigure.web.servlet.ServletWebSecurityAutoConfiguration;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

// 보안(인증)과 무관한 동작을 보는 테스트라 보안 자동 설정을 뺀다. 인증은 common.security 테스트가 맡는다
@WebMvcTest(controllers = TraceIdFilterTest.TraceProbeController.class,
		excludeAutoConfiguration = { SecurityAutoConfiguration.class, ServletWebSecurityAutoConfiguration.class })
// 테스트 클래스 안의 클래스는 스캔에서 빠지므로 직접 등록한다
@Import(TraceIdFilterTest.TraceProbeController.class)
@ExtendWith(OutputCaptureExtension.class)
@DisplayName("traceId")
class TraceIdFilterTest {

	static final String TRACE_ID_FORMAT = "[0-9a-f]{32}";

	@Autowired
	MockMvc mockMvc;

	@Test
	@DisplayName("성공 응답에도 X-Trace-Id 헤더가 있다")
	void successResponseHasTraceIdHeader() throws Exception {
		var traceId = traceIdOf(mockMvc.perform(get("/test/trace")).andExpect(status().isOk()));

		assertThat(traceId).matches(TRACE_ID_FORMAT);
	}

	@Test
	@DisplayName("요청마다 traceId가 다르다")
	void differsPerRequest() throws Exception {
		var first = traceIdOf(mockMvc.perform(get("/test/trace")));
		var second = traceIdOf(mockMvc.perform(get("/test/trace")));

		assertThat(first).isNotEqualTo(second);
	}

	@Test
	@DisplayName("요청 처리 중 MDC의 traceId는 응답 헤더와 같다")
	void mdcMatchesHeaderDuringRequest() throws Exception {
		var result = mockMvc.perform(get("/test/trace")).andReturn();

		assertThat(result.getResponse().getContentAsString())
				.isNotEmpty()
				.isEqualTo(result.getResponse().getHeader(TraceIdFilter.HEADER));
	}

	@Test
	@DisplayName("요청이 끝나면 MDC에서 traceId를 지운다")
	void clearsMdcAfterRequest() throws Exception {
		mockMvc.perform(get("/test/trace"));

		assertThat(MDC.get(TraceIdFilter.MDC_KEY)).isNull();
	}

	@Test
	@DisplayName("요청 처리 중 남긴 로그에 traceId가 찍힌다")
	void logsIncludeTraceId(CapturedOutput output) throws Exception {
		var traceId = traceIdOf(mockMvc.perform(get("/test/trace")));

		assertThat(traceId).isNotNull();
		assertThat(output).containsPattern("\\[" + traceId + "\\].*trace probe");
	}

	@Test
	@DisplayName("요청에 X-Trace-Id를 보내도 쓰지 않고 서버가 새로 만든다")
	void ignoresClientTraceId() throws Exception {
		var traceId = traceIdOf(mockMvc.perform(get("/test/trace").header(TraceIdFilter.HEADER, "client-sent-id")));

		assertThat(traceId).matches(TRACE_ID_FORMAT);
	}

	static String traceIdOf(ResultActions actions) {
		return actions.andReturn().getResponse().getHeader(TraceIdFilter.HEADER);
	}

	// @TestComponent: 전체 앱 테스트(@SpringBootTest)의 컴포넌트 스캔에 섞이지 않게 한다
	@TestComponent
	@RestController
	static class TraceProbeController {

		private static final Logger log = LoggerFactory.getLogger(TraceProbeController.class);

		@GetMapping("/test/trace")
		String trace() {
			log.info("trace probe");
			return String.valueOf(MDC.get(TraceIdFilter.MDC_KEY));
		}
	}
}
