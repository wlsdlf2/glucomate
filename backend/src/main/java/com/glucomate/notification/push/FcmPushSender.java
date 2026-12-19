package com.glucomate.notification.push;

import java.util.Map;
import java.util.function.Supplier;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatusCode;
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
		var body = Map.of("message", Map.of("token", token, "notification",
				Map.of("title", message.title(), "body", message.body()), "data", message.data()));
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
			if (unregistered(e.getStatusCode(), e.getResponseBodyAsString())) {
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

	/** FCM 문서: 앱을 지웠거나 토큰이 만료되면 404 UNREGISTERED */
	private static boolean unregistered(HttpStatusCode status, String body) {
		return status.value() == 404 || body.contains("UNREGISTERED");
	}

}
