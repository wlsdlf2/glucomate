package com.glucomate.notification.application;

import java.time.Clock;
import java.time.Instant;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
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

/**
 * 알림 하나를 기록하고 사용자의 모든 기기로 보낸다. 모르는 토큰은 지운다. 외부 발송(FCM)은 트랜잭션 밖에서 해 DB 커넥션을 오래 잡지 않는다.
 */
@Service
public class NotificationDispatcher {

	private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(NotificationDispatcher.class);

	private final DeviceTokenRepository tokens;

	private final NotificationLogRepository logs;

	private final PushSender sender;

	private final Clock clock;

	private final TransactionTemplate tx;

	private final FrequencyService frequency;

	NotificationDispatcher(DeviceTokenRepository tokens, NotificationLogRepository logs, PushSender sender,
			Clock clock, PlatformTransactionManager transactions, FrequencyService frequency) {
		this.tokens = tokens;
		this.logs = logs;
		this.sender = sender;
		this.clock = clock;
		this.tx = new TransactionTemplate(transactions);
		this.frequency = frequency;
	}

	/**
	 * 같은 알림 키(dedupKey)로 이미 남긴 알림이면 보내지 않고 그 기록 id를 돌려준다. 결과는 SENT(한 기기라도 성공) · FAILED(모두 실패) ·
	 * NO_DEVICE로 남긴다.
	 * @return 알림 기록 id
	 */
	public long send(long userId, PushMessage message, Instant scheduledAt) {
		var key = message.get("dedupKey");
		var existing = existing(userId, key);
		if (existing != null) {
			return existing;
		}
		Long id;
		try {
			id = tx.execute(status -> logs.saveAndFlush(log(userId, message, "SCHEDULED", scheduledAt)).getId());
		}
		catch (DataIntegrityViolationException e) {
			// 같은 키를 다른 회차가 먼저 남겼다
			var raced = existing(userId, key);
			if (raced == null) {
				throw e;
			}
			return raced;
		}
		var withId = message.with("notificationId", id);
		var outcome = "FAILED";
		try {
			var devices = tx.execute(status -> tokens.findByUserId(userId));
			boolean anySent = false;
			for (var device : devices) {
				var result = sendTo(device.getToken(), withId);
				if (result == PushResult.SENT) {
					anySent = true;
				}
				else if (result == PushResult.UNREGISTERED) {
					tx.executeWithoutResult(status -> tokens.deleteByToken(device.getToken()));
				}
			}
			outcome = devices.isEmpty() ? "NO_DEVICE" : anySent ? "SENT" : "FAILED";
		}
		finally {
			// 중간에 예외가 나도 SCHEDULED로 남기지 않는다
			var finalOutcome = outcome;
			tx.executeWithoutResult(status -> logs.findById(id).orElseThrow().delivered(finalOutcome, clock.instant()));
		}
		return id;
	}

	/** 발송기의 예상 밖 예외는 그 기기만 실패로 (토큰 · 문구는 로그에 남기지 않음) */
	private PushResult sendTo(String token, PushMessage message) {
		try {
			return sender.send(token, message);
		}
		catch (RuntimeException e) {
			log.warn("푸시 발송 예외 type={} error={}", message.get("type"), e.getClass().getSimpleName());
			return PushResult.FAILED;
		}
	}

	private Long existing(long userId, String key) {
		if (key == null) {
			return null;
		}
		return tx.execute(status -> logs.findByUserIdAndDedupKey(userId, key).map(NotificationLog::getId).orElse(null));
	}

	private NotificationLog log(long userId, PushMessage message, String status, Instant scheduledAt) {
		return NotificationLog.of(userId, message.type().name(), message.get("mealType"),
				longOrNull(message.get("mealRecordId")), longOrNull(message.get("scheduleId")), message.get("dedupKey"),
				status, scheduledAt, clock.instant());
	}

	/** 하루 상한으로 보내지 않은 알림을 남긴다 */
	@Transactional
	public void skipByCap(long userId, PushMessage message, Instant scheduledAt) {
		if (existing(userId, message.get("dedupKey")) == null) {
			logs.save(log(userId, message, "SKIPPED_BY_CAP", scheduledAt));
		}
	}

	/** 첫 응답만 남긴다. 남의 알림은 404 */
	@Transactional
	public void respond(long userId, long notificationId, AlarmResponse response) {
		var log = logs.findByIdAndUserId(notificationId, userId)
			.orElseThrow(() -> new GlucomateException(CommonErrorCode.NOT_FOUND));
		if (log.respond(response.name(), clock.instant())) {
			frequency.answered(userId, log);
		}
	}

	private static Long longOrNull(String value) {
		return value == null ? null : Long.valueOf(value);
	}

}
