package com.glucomate.support;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicReference;

/**
 * 테스트용 시계. 정한 시각에 멈춰 있고, 테스트가 직접 시간을 옮긴다.
 * withZone으로 만든 시계도 같은 시각을 공유한다.
 */
public final class TestClock extends Clock {

	/** 기본 시각: 2026-12-16(수) 00:00 UTC = 서울 09:00 */
	public static final Instant DEFAULT_INSTANT = Instant.parse("2026-12-16T00:00:00Z");

	private final AtomicReference<Instant> now;

	private final ZoneId zone;

	private TestClock(AtomicReference<Instant> now, ZoneId zone) {
		this.now = now;
		this.zone = zone;
	}

	public static TestClock at(Instant instant) {
		return new TestClock(new AtomicReference<>(Objects.requireNonNull(instant)), ZoneOffset.UTC);
	}

	public static TestClock atDefault() {
		return at(DEFAULT_INSTANT);
	}

	public void advance(Duration duration) {
		now.updateAndGet(current -> current.plus(duration));
	}

	public void setInstant(Instant instant) {
		now.set(Objects.requireNonNull(instant));
	}

	public void reset() {
		now.set(DEFAULT_INSTANT);
	}

	@Override
	public Instant instant() {
		return now.get();
	}

	@Override
	public ZoneId getZone() {
		return zone;
	}

	@Override
	public Clock withZone(ZoneId zone) {
		return new TestClock(now, zone);
	}

}
