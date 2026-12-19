package com.glucomate.notification.push;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.glucomate.notification.domain.PushMessage;
import com.glucomate.notification.domain.PushResult;

/**
 * 가짜 발송 (`glucomate.push.provider=fake`, 기본). Firebase 키가 생기기 전 · 테스트에서 쓴다. 보낸 알림을 메모리에 남기고 로그는 유형 ·
 * 알림 id만. {@value #UNREGISTERED_PREFIX}로 시작하는 토큰은 모르는 토큰으로 답한다.
 */
public class FakePushSender implements PushSender {

	public static final String UNREGISTERED_PREFIX = "unregistered-";

	/** 이 접두어로 시작하는 토큰은 발송 실패로 답한다 */
	public static final String FAILING_PREFIX = "failing-";

	/** 이 접두어로 시작하는 토큰은 예상 밖 예외를 던진다 */
	public static final String THROWING_PREFIX = "throwing-";

	private static final Logger log = LoggerFactory.getLogger(FakePushSender.class);

	/** 토큰마다 최근 것만 */
	private static final int KEEP = 50;

	private final Map<String, List<PushMessage>> sent = new ConcurrentHashMap<>();

	@Override
	public PushResult send(String token, PushMessage message) {
		if (token.startsWith(UNREGISTERED_PREFIX)) {
			return PushResult.UNREGISTERED;
		}
		if (token.startsWith(FAILING_PREFIX)) {
			return PushResult.FAILED;
		}
		if (token.startsWith(THROWING_PREFIX)) {
			throw new IllegalStateException("fake push failure");
		}
		var list = sent.computeIfAbsent(token, t -> new ArrayList<>());
		synchronized (list) {
			list.add(message);
			if (list.size() > KEEP) {
				list.removeFirst();
			}
		}
		log.info("가짜 푸시 발송 type={} notificationId={}", message.get("type"), message.get("notificationId"));
		return PushResult.SENT;
	}

	public List<PushMessage> sentTo(String token) {
		var list = sent.getOrDefault(token, List.of());
		synchronized (list) {
			return List.copyOf(list);
		}
	}

}
