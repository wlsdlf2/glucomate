package com.glucomate.mission.application;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import com.glucomate.mission.MissionDayPerformed;
import com.glucomate.mission.domain.MissionJudge;
import com.glucomate.mission.domain.MissionResultJudge;
import com.glucomate.mission.domain.MissionSettings;
import com.glucomate.mission.domain.MissionStatus;
import com.glucomate.mission.domain.PerformedDay;
import com.glucomate.mission.store.MissionAttempt;
import com.glucomate.mission.store.MissionAttemptRepository;
import com.glucomate.mission.store.MissionLock;
import com.glucomate.mission.store.UserMission;
import com.glucomate.mission.store.UserMissionRepository;
import com.glucomate.user.UserService;

/**
 * 진행 중 실험의 수행한 날 · 상태를 기록으로 다시 계산한다 (docs/phase4-issues.md 34번). 기록 수정 · 삭제도 그대로
 * 반영하고, 새로 수행한 날이면 MissionDayPerformed를 발행한다. 끝난 실험은 다시 계산하지 않는다.
 */
@Service
public class MissionProgressService {

	private static final Logger log = LoggerFactory.getLogger(MissionProgressService.class);

	/** M-02: 기간 마지막 날 저녁 뒤 운동, M-07 결과용 다음 날 공복까지 읽는다 */

	private final UserMissionRepository missions;

	private final MissionAttemptRepository attempts;

	private final MissionRecordsReader records;

	private final MissionJudge judge;

	private final MissionSettings settings;

	private final UserService userService;

	private final ApplicationEventPublisher events;

	private final TransactionTemplate tx;

	private final MissionLock lock;

	private final Clock clock;

	MissionProgressService(UserMissionRepository missions, MissionAttemptRepository attempts,
			MissionRecordsReader records, MissionJudge judge, MissionSettings settings, UserService userService,
			ApplicationEventPublisher events, TransactionTemplate tx, MissionLock lock, Clock clock) {
		this.missions = missions;
		this.attempts = attempts;
		this.records = records;
		this.judge = judge;
		this.settings = settings;
		this.userService = userService;
		this.events = events;
		this.tx = tx;
		this.lock = lock;
		this.clock = clock;
	}

	/** 사용자의 진행 중 실험을 지금 기록으로 다시 계산 (실험이 없으면 아무것도 하지 않음) */
	public void refresh(long userId) {
		if (!missions.existsByUserIdAndStatus(userId, MissionStatus.IN_PROGRESS)) {
			return;
		}
		tx.executeWithoutResult(status -> {
			lock.lock(userId);
			refreshLocked(userId);
		});
	}

	/** 기간이 끝난 진행 중 실험이 있는 사용자를 다시 계산 (목표를 못 채웠으면 FAILED). 매시 작업 */
	public void closeEnded() {
		for (var userId : missions.findUserIdsWithEndedInProgress(clock.instant())) {
			try {
				refresh(userId);
			}
			catch (RuntimeException e) {
				// 한 사용자의 실패가 다른 사용자를 막지 않게. 예외 메시지에는 기록 내용이 들어갈 수 있어 남기지 않는다
				log.warn("실험 기간 끝 처리 실패 userId={} error={}", userId, e.getClass().getSimpleName());
			}
		}
	}

	/** 이미 사용자 잠금(MissionLock)을 잡은 트랜잭션에서 부른다 */
	void refreshLocked(long userId) {
		var running = missions.findForUpdate(userId, List.of(MissionStatus.IN_PROGRESS));
		if (running.isEmpty()) {
			return;
		}
		var zone = userService.zoneOf(userId);
		var now = clock.instant();
		var from = running.stream().map(UserMission::getStartsAt).min(Comparator.naturalOrder()).orElseThrow();
		var to = running.stream().map(UserMission::getEndsAt).max(Comparator.naturalOrder()).orElseThrow();
		var read = records.read(userId, from, to.plus(Duration.ofDays(MissionResultJudge.NEXT_DAY)));
		var today = LocalDate.ofInstant(now, zone);
		for (var mission : running) {
			var active = mission.toActive(settings.defaultDays());
			var days = judge.progress(active, read, zone).days();
			syncAttempts(mission, days, now, zone);
			mission.progress(days.size(), judge.statusAfter(active, days.size(), today), now);
		}
	}

	private void syncAttempts(UserMission mission, List<PerformedDay> days, Instant now, ZoneId zone) {
		var existing = new HashMap<LocalDate, MissionAttempt>();
		for (var attempt : attempts.findByUserMissionIdOrderByLocalDate(mission.getId())) {
			existing.put(attempt.getLocalDate(), attempt);
		}
		for (var day : days) {
			var attempt = existing.remove(day.date());
			if (attempt == null) {
				attempts.save(MissionAttempt.of(mission.getId(), day, now));
				events.publishEvent(new MissionDayPerformed(mission.getUserId(), mission.getId(), day.date(),
						day.performedAt(), now, now));
			}
			else {
				attempt.evidence(day);
			}
		}
		attempts.deleteAll(existing.values());
	}

}
