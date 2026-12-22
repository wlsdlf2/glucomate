package com.glucomate.common.ratelimit;

import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * 토큰 버킷: 한도만큼 몰아서 쓸 수 있고, 쓴 만큼은 기간에 걸쳐 고르게 다시 찬다. 서버 메모리에만 두므로 서버가 여러 대가 되면 공용 저장소로
 * 바꿔야 한다 (docs/decisions.md 2026-12-23).
 */
class RateLimiter {

	private final long limit;

	/** 한 번 분량이 다시 차는 데 걸리는 시간 */
	private final long nanosPerPermit;

	private final Map<String, Bucket> buckets;

	/** @param maxKeys 기억할 사용자 · IP 수. 넘치면 가장 오래 쓰지 않은 것부터 잊는다 */
	RateLimiter(int limit, Duration period, int maxKeys) {
		if (limit < 1 || maxKeys < 1 || period.toNanos() < limit) {
			throw new IllegalArgumentException("요청 횟수 제한 설정(glucomate.rate-limit)이 올바르지 않아요.");
		}
		this.limit = limit;
		this.nanosPerPermit = period.toNanos() / limit;
		this.buckets = new LinkedHashMap<>(16, 0.75f, true) {
			@Override
			protected boolean removeEldestEntry(Map.Entry<String, Bucket> eldest) {
				return size() > maxKeys;
			}
		};
	}

	/** @return 받으면 빈 값, 거절이면 다시 보낼 수 있을 때까지 남은 시간 */
	synchronized Optional<Duration> tryAcquire(String key, Instant now) {
		var bucket = buckets.computeIfAbsent(key, k -> new Bucket(now));
		// 쓴 분량(시간으로 환산)은 지난 시간만큼 준다. 시계가 뒤로 갔으면 그 시각부터 다시 센다
		long elapsed = Math.max(0, Duration.between(bucket.updatedAt, now).toNanos());
		bucket.usedNanos = Math.max(0, bucket.usedNanos - elapsed);
		bucket.updatedAt = now;
		long wait = bucket.usedNanos + nanosPerPermit - limit * nanosPerPermit;
		if (wait > 0) {
			return Optional.of(Duration.ofNanos(wait));
		}
		bucket.usedNanos += nanosPerPermit;
		return Optional.empty();
	}

	synchronized int size() {
		return buckets.size();
	}

	private static final class Bucket {

		private long usedNanos;

		private Instant updatedAt;

		private Bucket(Instant updatedAt) {
			this.updatedAt = updatedAt;
		}

	}

}
