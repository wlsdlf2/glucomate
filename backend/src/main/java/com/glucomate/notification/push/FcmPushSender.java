package com.glucomate.notification.push;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import com.glucomate.notification.domain.PushMessage;
import com.glucomate.notification.domain.PushResult;

/** FCM HTTP v1 발송 (`glucomate.push.provider=fcm`). 토큰은 로그에 남기지 않는다 */
public class FcmPushSender implements PushSender {

	private static final Logger log = LoggerFactory.getLogger(FcmPushSender.class);

	private final RestClient client;

	private final String projectId;

	private final Supplier<String> accessToken;

	public FcmPushSender(RestClient client, String projectId, Supplier<String> accessToken) {
		this.client = client;
		this.projectId = projectId;
		this.accessToken = accessToken;
	}

	@Override
	public PushResult send(String token, PushMessage message) {
		// Android는 data만 보내야 앱이 버튼을 붙여 직접 그린다. iOS(아직 없음)는 data만으로는 안 보여 aps.alert를 함께 둔다
		var data = new HashMap<>(message.data());
		data.put("title", message.title());
		data.put("body", message.body());
		var alert = Map.of("title", message.title(), "body", message.body());
		var body = Map.of("message", Map.of("token", token, "data", data, "android", Map.of("priority", "HIGH"), "apns",
				Map.of("payload", Map.of("aps", Map.of("alert", alert)))));
		try {
			client.post()
				.uri("https://fcm.googleapis.com/v1/projects/{project}/messages:send", projectId)
				.header("Authorization", "Bearer " + accessToken.get())
				.contentType(MediaType.APPLICATION_JSON)
				.body(body)
				.retrieve()
				.toBodilessEntity();
			return PushResult.SENT;
		}
		catch (RestClientResponseException e) {
			if (unregistered(e.getResponseBodyAsString())) {
				return PushResult.UNREGISTERED;
			}
			log.warn("FCM 발송 실패 status={} type={}", e.getStatusCode().value(), message.get("type"));
			return PushResult.FAILED;
		}
		catch (RestClientException | IllegalStateException e) {
			log.warn("FCM 발송 실패 error={} type={}", e.getClass().getSimpleName(), message.get("type"));
			return PushResult.FAILED;
		}
	}

	/**
	 * FCM 문서: 앱을 지웠거나 토큰이 만료되면 404에 errorCode UNREGISTERED. 404만으로는 판단하지 않는다 (프로젝트 id가 틀려도
	 * 404라 모든 토큰을 지우게 됨)
	 */
	private static boolean unregistered(String body) {
		return body != null && body.contains("\"UNREGISTERED\"");
	}

}
