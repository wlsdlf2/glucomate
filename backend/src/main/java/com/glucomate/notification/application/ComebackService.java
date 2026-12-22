package com.glucomate.notification.application;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import java.util.stream.Stream;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.glucomate.medication.MedicationReadService;
import com.glucomate.notification.domain.RecordGap;
import com.glucomate.record.RecordReadService;
import com.glucomate.user.UserService;

/** 복귀 환영 (S14): 오래 쉬고 돌아왔을 때 공백마다 한 번 */
@Service
public class ComebackService {

	private final RecordReadService records;

	private final MedicationReadService medications;

	private final UserService users;

	private final RecordGap gap;

	private final JdbcClient jdbc;

	private final Clock clock;

	ComebackService(RecordReadService records, MedicationReadService medications, UserService users, RecordGap gap,
			JdbcClient jdbc, Clock clock) {
		this.records = records;
		this.medications = medications;
		this.users = users;
		this.gap = gap;
		this.jdbc = jdbc;
		this.clock = clock;
	}

	/** 마지막 기록 · 복약 체크에서 센다. 한 번도 남긴 적이 없으면(가입만 함) 환영하지 않는다 */
	@Transactional(readOnly = true)
	public Comeback of(long userId) {
		var last = Stream.of(records.lastRecordedAt(userId), medications.lastCheckedAt(userId))
			.flatMap(Optional::stream)
			.max(Instant::compareTo);
		if (last.isEmpty()) {
			return new Comeback(false, null);
		}
		var zone = users.zoneOf(userId);
		var lastDay = last.get().atZone(zone).toLocalDate();
		var days = ChronoUnit.DAYS.between(lastDay, LocalDate.now(clock.withZone(zone)));
		// 건강정보 동의를 철회했으면 기록할 수 없으니 다시 시작하자고 하지 않는다
		boolean due = gap.welcomesBack((int) days) && !seenSince(userId, last.get())
				&& users.isHealthConsentActive(userId);
		return new Comeback(due, lastDay);
	}

	@Transactional
	public void checked(long userId) {
		jdbc.sql("""
				insert into comeback_checks (user_id, checked_at) values (:userId, :now)
				on conflict (user_id) do update set checked_at = excluded.checked_at""")
			.param("userId", userId)
			.param("now", Timestamp.from(clock.instant()))
			.update();
	}

	private boolean seenSince(long userId, Instant last) {
		return jdbc.sql("select exists(select 1 from comeback_checks where user_id = :userId and checked_at >= :last)")
			.param("userId", userId)
			.param("last", Timestamp.from(last))
			.query(Boolean.class)
			.single();
	}

	/** @param lastRecordedOn 마지막으로 기록 · 복약 체크를 남긴 날 (없으면 null) */
	public record Comeback(boolean due, LocalDate lastRecordedOn) {
	}

}
