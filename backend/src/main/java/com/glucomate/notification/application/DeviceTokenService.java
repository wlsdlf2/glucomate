package com.glucomate.notification.application;

import java.time.Clock;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.glucomate.common.error.CommonErrorCode;
import com.glucomate.common.error.GlucomateException;
import com.glucomate.notification.NotificationErrorCode;
import com.glucomate.notification.domain.DeviceTokenRule;
import com.glucomate.notification.store.DeviceToken;
import com.glucomate.notification.store.DeviceTokenRepository;

/** 푸시 토큰 등록 · 지우기 (토큰은 로그에 남기지 않음) */
@Service
@Transactional
public class DeviceTokenService {

	private final DeviceTokenRepository tokens;

	private final Clock clock;

	DeviceTokenService(DeviceTokenRepository tokens, Clock clock) {
		this.tokens = tokens;
		this.clock = clock;
	}

	/** 같은 토큰이면 주인 · 시각을 바꾼다 */
	public void register(long userId, String platform, String token) {
		if (!DeviceTokenRule.valid(token)) {
			throw new GlucomateException(NotificationErrorCode.DEVICE_TOKEN_INVALID);
		}
		var now = clock.instant();
		tokens.findByToken(token)
			.ifPresentOrElse(device -> device.seen(userId, platform, now),
					() -> tokens.save(DeviceToken.create(userId, platform, token, now)));
	}

	/** 내 토큰이 아니면 404 */
	public void delete(long userId, String token) {
		var device = tokens.findByToken(token)
			.filter(d -> d.getUserId() == userId)
			.orElseThrow(() -> new GlucomateException(CommonErrorCode.NOT_FOUND));
		tokens.delete(device);
	}

}
