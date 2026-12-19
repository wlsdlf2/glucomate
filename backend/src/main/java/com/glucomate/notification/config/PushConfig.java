package com.glucomate.notification.config;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Clock;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

import com.glucomate.common.error.ErrorCodes;
import com.glucomate.notification.NotificationErrorCode;
import com.glucomate.notification.push.FakePushSender;
import com.glucomate.notification.push.FcmPushSender;
import com.glucomate.notification.push.PushSender;
import com.glucomate.notification.push.ServiceAccountToken;

/** 발송 방식: fake(기본, Firebase 키가 생기기 전) · fcm (docs/phase4-issues.md 40번) */
@Configuration
class PushConfig {

	@Bean
	@ConditionalOnProperty(name = "glucomate.push.provider", havingValue = "fake", matchIfMissing = true)
	FakePushSender fakePushSender() {
		return new FakePushSender();
	}

	@Bean
	@ConditionalOnProperty(name = "glucomate.push.provider", havingValue = "fcm")
	PushSender fcmPushSender(@Value("${glucomate.push.fcm.project-id}") String projectId,
			@Value("${glucomate.push.fcm.credentials}") String credentials,
			@Value("${glucomate.push.fcm.connect-timeout}") java.time.Duration connectTimeout,
			@Value("${glucomate.push.fcm.read-timeout}") java.time.Duration readTimeout, Clock clock)
			throws IOException {
		// 타임아웃 없이 멈추면 토큰 발급(synchronized)부터 모든 발송이 줄줄이 멈춘다
		var factory = new org.springframework.http.client.SimpleClientHttpRequestFactory();
		factory.setConnectTimeout(connectTimeout);
		factory.setReadTimeout(readTimeout);
		var client = RestClient.builder().requestFactory(factory).build();
		var token = new ServiceAccountToken(ServiceAccountToken.Account.read(Path.of(credentials)), client, clock);
		return new FcmPushSender(client, projectId, token);
	}

	@Bean
	ErrorCodes notificationErrorCodes() {
		return ErrorCodes.of(NotificationErrorCode.values());
	}

}
