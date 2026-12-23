package com.glucomate.notification.push;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import com.glucomate.notification.domain.PushMessage;
import com.glucomate.notification.domain.PushResult;

class FcmPushSenderTest {

	MockRestServiceServer server;

	FcmPushSender sender;

	@BeforeEach
	void setUp() {
		var builder = RestClient.builder();
		server = MockRestServiceServer.bindTo(builder).build();
		sender = new FcmPushSender(builder.build(), "demo-project", () -> "access-1");
	}

	static final PushMessage MESSAGE = new PushMessage("공복 혈당", "아침 공복 혈당을 적어 볼까요?",
			Map.of("type", "FASTING", "notificationId", "9"));

	@Test
	@DisplayName("앱이 버튼을 붙여 직접 그리도록 data 메시지로 보낸다 (제목 · 본문도 data에, 높은 우선순위)")
	void sends() {
		server.expect(requestTo("https://fcm.googleapis.com/v1/projects/demo-project/messages:send"))
			.andExpect(method(HttpMethod.POST))
			.andExpect(header("Authorization", "Bearer access-1"))
			.andExpect(jsonPath("$.message.token").value("device-1"))
			.andExpect(jsonPath("$.message.notification").doesNotExist())
			.andExpect(jsonPath("$.message.data.title").value("공복 혈당"))
			.andExpect(jsonPath("$.message.data.body").value("아침 공복 혈당을 적어 볼까요?"))
			.andExpect(jsonPath("$.message.android.priority").value("HIGH"))
			.andExpect(jsonPath("$.message.apns.payload.aps.alert.title").value("공복 혈당"))
			.andExpect(jsonPath("$.message.data.notificationId").value("9"))
			.andRespond(withSuccess("{\"name\":\"projects/demo-project/messages/1\"}", MediaType.APPLICATION_JSON));

		assertThat(sender.send("device-1", MESSAGE)).isEqualTo(PushResult.SENT);
		server.verify();
	}

	@Test
	@DisplayName("모르는 토큰(404 UNREGISTERED)이면 UNREGISTERED")
	void unregistered() {
		server.expect(requestTo("https://fcm.googleapis.com/v1/projects/demo-project/messages:send"))
			.andRespond(withStatus(HttpStatus.NOT_FOUND).contentType(MediaType.APPLICATION_JSON)
				.body("{\"error\":{\"status\":\"NOT_FOUND\",\"details\":[{\"errorCode\":\"UNREGISTERED\"}]}}"));

		assertThat(sender.send("device-1", MESSAGE)).isEqualTo(PushResult.UNREGISTERED);
	}

	@Test
	@DisplayName("404여도 UNREGISTERED가 아니면 FAILED (프로젝트 id를 잘못 넣었을 때 모든 토큰을 지우지 않게)")
	void notFoundButNotUnregistered() {
		server.expect(requestTo("https://fcm.googleapis.com/v1/projects/demo-project/messages:send"))
			.andRespond(withStatus(HttpStatus.NOT_FOUND).contentType(MediaType.APPLICATION_JSON)
				.body("{\"error\":{\"code\":404,\"status\":\"NOT_FOUND\",\"message\":\"Requested entity was not found.\"}}"));

		assertThat(sender.send("device-1", MESSAGE)).isEqualTo(PushResult.FAILED);
	}

	@Test
	@DisplayName("그 밖의 실패는 FAILED (예외를 던지지 않음)")
	void failed() {
		server.expect(requestTo("https://fcm.googleapis.com/v1/projects/demo-project/messages:send"))
			.andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR));

		assertThat(sender.send("device-1", MESSAGE)).isEqualTo(PushResult.FAILED);
	}

}
