package com.glucomate.mission.application;

import java.time.Clock;
import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.support.TransactionTemplate;

import com.glucomate.mission.domain.MissionStatus;
import com.glucomate.mission.domain.MissionTarget;
import com.glucomate.mission.store.UserMissionRepository;

/** 제안 저장이 커밋되면 별도 스레드에서 제목을 다듬는다 (요청 · 잠금을 기다리게 하지 않음) */
@Component
class MissionTitleJobs implements MissionTitlePolisher.Store {

	private final MissionTitlePolisher polisher;

	private final UserMissionRepository missions;

	private final TransactionTemplate tx;

	private final Clock clock;

	private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();

	MissionTitleJobs(MissionTitles titles, UserMissionRepository missions, PlatformTransactionManager transactions,
			Clock clock) {
		this.polisher = new MissionTitlePolisher(titles, this);
		this.missions = missions;
		this.tx = new TransactionTemplate(transactions);
		this.clock = clock;
	}

	@jakarta.annotation.PreDestroy
	void close() {
		executor.shutdownNow();
	}

	@TransactionalEventListener
	void on(MissionTitlePolisher.Requested event) {
		executor.submit(() -> polisher.polish(event.missionIds()));
	}

	@Override
	public Optional<MissionTarget> suggestedTarget(long missionId) {
		return tx.execute(status -> missions.findById(missionId)
			.filter(m -> m.getStatus() == MissionStatus.SUGGESTED)
			.map(m -> m.target()));
	}

	@Override
	public boolean retitle(long missionId, String expected, String title) {
		Integer changed = tx.execute(status -> missions.retitle(missionId, expected, title, clock.instant()));
		return changed != null && changed > 0;
	}

}
