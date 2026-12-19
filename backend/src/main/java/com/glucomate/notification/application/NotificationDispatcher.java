package com.glucomate.notification.application;

import java.time.Clock;
import java.time.Instant;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.glucomate.common.error.CommonErrorCode;
import com.glucomate.common.error.GlucomateException;
import com.glucomate.notification.domain.AlarmResponse;
import com.glucomate.notification.domain.PushMessage;
import com.glucomate.notification.domain.PushResult;
import com.glucomate.notification.push.PushSender;
import com.glucomate.notification.store.DeviceTokenRepository;
import com.glucomate.notification.store.NotificationLog;
import com.glucomate.notification.store.NotificationLogRepository;

/** 알림 하나를 기록하고 사용자의 모든 기기로 보낸다. 모르는 토큰은 지운다 */
@Service
public class NotificationDispatcher {

	private final DeviceTokenRepository tokens;

	private final NotificationLogRepository logs;

	private final PushSender sender;

	private final Clock clock;

	NotificationDispatcher(DeviceTokenRepository tokens, NotificationLogRepository logs, PushSender sender,
			Clock clock) {
		this.tokens = tokens;
		this.logs = logs;
		this.sender = sender;
		this.clock = clock;
	}

	/** @return 알림 기록 id */
	@Transactional
	public long send(long userId, PushMessage message, Instant scheduledAt) {
		var log = logs.save(NotificationLog.of(userId, message.type().name(), message.get("mealType"),
				longOrNull(message.get("mealRecordId")), longOrNull(message.get("scheduleId")), message.get("dedupKey"),
				"SENT", scheduledAt, clock.instant()));
		var withId = message.with("notificationId", log.getId());
		for (var device : tokens.findByUserId(userId)) {
			if (sender.send(device.getToken(), withId) == PushResult.UNREGISTERED) {
				tokens.deleteByToken(device.getToken());
			}
		}
		return log.getId();
	}

	/** 하루 상한으로 보내지 않은 알림을 남긴다 */
	@Transactional
	public void skipByCap(long userId, PushMessage message, Instant scheduledAt) {
		logs.save(NotificationLog.of(userId, message.type().name(), message.get("mealType"),
				longOrNull(message.get("mealRecordId")), longOrNull(message.get("scheduleId")), message.get("dedupKey"),
				"SKIPPED_BY_CAP", scheduledAt, clock.instant()));
	}

	/** 첫 응답만 남긴다. 남의 알림은 404 */
	@Transactional
	public void respond(long userId, long notificationId, AlarmResponse response) {
		logs.findByIdAndUserId(notificationId, userId)
			.orElseThrow(() -> new GlucomateException(CommonErrorCode.NOT_FOUND))
			.respond(response.name(), clock.instant());
	}

	private static Long longOrNull(String value) {
		return value == null ? null : Long.valueOf(value);
	}

}
