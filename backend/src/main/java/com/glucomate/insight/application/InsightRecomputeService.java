package com.glucomate.insight.application;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.TreeSet;
import java.util.concurrent.atomic.AtomicReference;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import com.glucomate.insight.InsightUpdated;
import com.glucomate.insight.config.InsightProperties;
import com.glucomate.insight.domain.InsightOutcome;
import com.glucomate.insight.domain.InsightSettings;
import com.glucomate.insight.store.InsightStore;
import com.glucomate.insight.store.RecomputeRequests;
import com.glucomate.insight.store.RecomputeRequests.Claim;
import com.glucomate.record.RecordReadService;

/**
 * 인사이트 재계산 (18번). 기록 이벤트가 요청을 남기고, 주기 작업이 첫 요청 뒤 일정 시간이 지난 사용자만 계산한다. 결과가
 * 바뀐 것만 저장하고 InsightUpdated를 발행한다.
 */
@Service
public class InsightRecomputeService {

	private static final Logger log = LoggerFactory.getLogger(InsightRecomputeService.class);

	private final RecomputeRequests requests;

	private final InsightStore store;

	private final RecordReadService records;

	private final InsightCalculation calculation;

	private final InsightSettings settings;

	private final InsightProperties properties;

	private final ApplicationEventPublisher events;

	private final Clock clock;

	private final TransactionTemplate transaction;

	InsightRecomputeService(RecomputeRequests requests, InsightStore store, RecordReadService records,
			InsightCalculation calculation, InsightSettings settings, InsightProperties properties,
			ApplicationEventPublisher events, Clock clock, PlatformTransactionManager transactionManager) {
		this.requests = requests;
		this.store = store;
		this.records = records;
		this.calculation = calculation;
		this.settings = settings;
		this.properties = properties;
		this.events = events;
		this.clock = clock;
		this.transaction = new TransactionTemplate(transactionManager);
	}

	/** 그 사용자의 재계산을 요청한다 (같은 사용자는 한 줄) */
	public void request(long userId) {
		requests.request(userId, clock.instant());
	}

	/**
	 * 첫 요청 뒤 묶는 시간이 지난 요청을 하나씩 잠가 계산한다. 계산한 사용자 수를 돌려준다. 사용자마다 트랜잭션을 나누고,
	 * 계산이 실패한 사용자는 요청을 뒤로 미뤄(30초 · 60초 … 최대 설정값) 다른 사용자를 막지 않는다.
	 */
	public int runDue() {
		int computed = 0;
		for (int handled = 0; handled < properties.recomputeBatchSize(); handled++) {
			var now = clock.instant();
			var debounce = Duration.ofSeconds(properties.recomputeDebounceSeconds());
			var current = new AtomicReference<Claim>();
			try {
				Boolean done = transaction.execute(status -> requests.claimDue(now.minus(debounce)).map(claim -> {
					current.set(claim);
					recompute(claim.userId());
					requests.finish(claim);
					return true;
				}).orElse(false));
				if (!Boolean.TRUE.equals(done)) {
					break;
				}
				computed++;
			}
			catch (RuntimeException e) {
				var claim = current.get();
				if (claim == null) {
					throw e;
				}
				// 메시지에 기록 내용이 들어갈 수 있어 종류만 남긴다
				log.warn("인사이트 재계산 실패 userId={} failures={} error={}", claim.userId(), claim.failures() + 1,
						e.getClass().getSimpleName());
				var delay = failureDelay(claim.failures(), debounce);
				transaction.executeWithoutResult(status -> requests.postpone(claim, now.plus(delay).minus(debounce)));
			}
		}
		return computed;
	}

	/** n번 실패한 뒤 다시 계산하기까지: 묶는 시간 × 2^n, 최대 설정값 */
	private Duration failureDelay(int failures, Duration debounce) {
		var max = Duration.ofMinutes(properties.recomputeFailureMaxDelayMinutes());
		// 2^n 계산이 넘치지 않게 막는 값 (기준값이 아님): 20번이면 이미 최대 간격을 넘는다
		if (failures >= 20) {
			return max;
		}
		var delay = debounce.multipliedBy(1L << failures);
		return delay.compareTo(max) > 0 ? max : delay;
	}

	/**
	 * 하루 1회: 계산 기간 안 기록이 있거나 활성 인사이트가 있는 사용자마다 요청을 남긴다 (30일 창이 밀려 사라질 인사이트도
	 * 다시 보게). 계산은 runDue가 한다.
	 */
	public void enqueueAll() {
		var now = clock.instant();
		// 계산 기간은 사용자 타임존의 날짜 기준이라, UTC로는 하루 앞까지 넓게 본다
		var since = now.minus(Duration.ofDays(settings.windowDays() + 1L));
		var userIds = new TreeSet<Long>(records.usersWithRecordsSince(since));
		userIds.addAll(store.usersWithActiveInsights());
		requests.requestAll(userIds, now);
	}

	/** 지금 기록으로 다시 계산해 바뀐 것만 저장한다 */
	@Transactional
	public void recompute(long userId) {
		var now = clock.instant();
		save(userId, calculation.outcomeFor(userId, now), now);
	}

	private void save(long userId, InsightOutcome outcome, Instant now) {
		var active = new HashMap<String, InsightStore.StoredInsight>();
		store.findActive(userId).forEach(s -> active.put(s.type() + "|" + s.subjectKey(), s));
		for (var result : outcome.results()) {
			var existing = active.remove(result.type().code() + "|" + result.subjectKey());
			if (existing != null && existing.sameContentAs(result)) {
				if (!existing.periodStart().equals(result.periodStart())
						|| !existing.periodEnd().equals(result.periodEnd())) {
					store.movePeriod(existing.id(), result.periodStart(), result.periodEnd(), now);
				}
				continue;
			}
			if (existing != null) {
				store.deactivate(existing.id());
			}
			long id = store.insert(userId, result, existing != null ? existing.activatedAt() : now, now);
			events.publishEvent(new InsightUpdated(userId, id, result.type().code(), result.subjectKey()));
		}
		// 조건이 깨진 인사이트
		active.values().forEach(gone -> store.deactivate(gone.id()));
	}

}
