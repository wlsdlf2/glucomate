package com.glucomate.mission.application;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.glucomate.common.error.CommonErrorCode;
import com.glucomate.common.error.GlucomateException;
import com.glucomate.mission.MissionErrorCode;
import com.glucomate.mission.MissionResultChecked;
import com.glucomate.mission.domain.MissionJudge;
import com.glucomate.mission.domain.MissionRecords;
import com.glucomate.mission.domain.MissionResult;
import com.glucomate.mission.domain.MissionResultJudge;
import com.glucomate.mission.domain.MissionSettings;
import com.glucomate.mission.domain.MissionStatus;
import com.glucomate.mission.domain.PerformedDay;
import com.glucomate.mission.domain.Stat;
import com.glucomate.mission.store.MissionLock;
import com.glucomate.mission.store.UserMission;
import com.glucomate.mission.store.UserMissionRepository;
import com.glucomate.user.UserService;

/**
 * 실험 목록 · 상세 · 수락 · 거절 · 한 주 더 · 결과 (docs/phase4-issues.md 35번). 모든 요청은 사용자 잠금 안에서 기간 끝 ·
 * 오늘 제안을 먼저 맞춘다. 남의 실험은 404.
 */
@Service
public class MissionService {

	/** 상태를 주지 않은 목록에 넣는 최근 끝난 실험 수 */
	private static final int RECENT_ENDED = 10;

	/** 상태를 준 목록의 최대 수 */
	private static final int MAX_LIST = 50;

	/** M-02 마지막 날 저녁 뒤 운동, M-07 마지막 날 저녁 다음 날 공복까지 */

	private final UserMissionRepository missions;

	private final MissionProgressService progress;

	private final MissionSuggestions suggestions;

	private final MissionRecordsReader records;

	private final MissionJudge judge;

	private final MissionResultJudge resultJudge;

	private final MissionSettings settings;

	private final UserService userService;

	private final MissionLock lock;

	private final ApplicationEventPublisher events;

	private final Clock clock;

	MissionService(UserMissionRepository missions, MissionProgressService progress, MissionSuggestions suggestions,
			MissionRecordsReader records, MissionJudge judge, MissionResultJudge resultJudge, MissionSettings settings,
			UserService userService, MissionLock lock, ApplicationEventPublisher events, Clock clock) {
		this.missions = missions;
		this.progress = progress;
		this.suggestions = suggestions;
		this.records = records;
		this.judge = judge;
		this.resultJudge = resultJudge;
		this.settings = settings;
		this.userService = userService;
		this.lock = lock;
		this.events = events;
		this.clock = clock;
	}

	/** 상태를 주지 않으면 오늘 제안 · 진행 중 · 최근 끝난 실험. 제안은 만든 순서, 나머지는 최근 순 */
	@Transactional
	public List<MissionView> list(long userId, Collection<MissionStatus> statuses) {
		var context = prepare(userId);
		List<UserMission> found;
		if (statuses == null || statuses.isEmpty()) {
			found = new ArrayList<>();
			found.addAll(missions.findByUserIdAndStatusOrderById(userId, MissionStatus.SUGGESTED));
			found.addAll(missions.findByStatuses(userId, List.of(MissionStatus.IN_PROGRESS), Limit.of(MAX_LIST)));
			found.addAll(missions.findByStatuses(userId, List.of(MissionStatus.COMPLETED, MissionStatus.FAILED),
					Limit.of(RECENT_ENDED)));
		}
		else {
			found = new ArrayList<>(missions.findByStatuses(userId, Set.copyOf(statuses), Limit.of(MAX_LIST)));
			found.sort(Comparator.comparing((UserMission m) -> m.getStatus() != MissionStatus.SUGGESTED)
				.thenComparing(m -> m.getStatus() == MissionStatus.SUGGESTED ? m.getId() : -m.getId()));
		}
		return found.stream().map(m -> viewOf(m, context.today())).toList();
	}

	/** 상세: 기간의 날짜별 수행 · 수행한 식사 */
	@Transactional
	public MissionDetail detail(long userId, long id) {
		var context = prepare(userId);
		var mission = found(userId, id);
		if (mission.getStartsAt() == null) {
			return new MissionDetail(viewOf(mission, context.today()), List.of(), List.of());
		}
		var active = mission.toActive(settings.defaultDays());
		var read = readForMission(mission);
		var done = judge.progress(active, read, context.zone());
		Set<LocalDate> performed = done.days().stream().map(PerformedDay::date).collect(Collectors.toSet());
		var days = new ArrayList<DayView>();
		for (var date = active.period().startDate(); !date.isAfter(active.period().endDate()); date = date.plusDays(1)) {
			days.add(new DayView(date, performed.contains(date)));
		}
		var mealIds = new HashSet<>(done.mealIds());
		var meals = read.meals()
			.stream()
			.filter(m -> mealIds.contains(m.id()))
			.sorted(Comparator.comparing(MissionRecords.Meal::eatenAt))
			.map(m -> new MealView(m.id(), LocalDate.ofInstant(m.eatenAt(), context.zone()), m.menuText(),
					read.pairs()
						.stream()
						.filter(p -> p.mealId() == m.id())
						.map(MissionRecords.Pair::riseMgDl)
						.findFirst()
						.orElse(null)))
			.toList();
		return new MissionDetail(viewOf(mission, context.today()), List.copyOf(days), meals);
	}

	/** 오늘 제안을 수락하면 바로 진행 중. 진행 중이 상한이면 MISSION_LIMIT_EXCEEDED */
	@Transactional
	public MissionView accept(long userId, long id) {
		var context = prepare(userId);
		var mission = found(userId, id);
		if (mission.getStatus() != MissionStatus.SUGGESTED || !mission.getSuggestedOn().equals(context.today())) {
			throw new GlucomateException(MissionErrorCode.MISSION_INVALID_STATE);
		}
		requireRoom(userId);
		start(mission, context.zone());
		return viewOf(mission, context.today());
	}

	/** 제안 거절 · 진행 중 그만두기 */
	@Transactional
	public MissionView dismiss(long userId, long id) {
		var context = prepare(userId);
		var mission = found(userId, id);
		if (mission.getStatus() != MissionStatus.SUGGESTED && mission.getStatus() != MissionStatus.IN_PROGRESS) {
			throw new GlucomateException(MissionErrorCode.MISSION_INVALID_STATE);
		}
		mission.changeStatus(MissionStatus.DISMISSED, clock.instant());
		return viewOf(mission, context.today());
	}

	/** 한 주 더: 끝난 실험을 같은 내용으로 오늘부터 다시 */
	@Transactional
	public MissionView retry(long userId, long id) {
		var context = prepare(userId);
		var source = found(userId, id);
		if (!source.getStatus().ended()) {
			throw new GlucomateException(MissionErrorCode.MISSION_INVALID_STATE);
		}
		requireRoom(userId);
		var mission = missions.save(UserMission.retryOf(source, clock.instant()));
		start(mission, context.zone());
		return viewOf(mission, context.today());
	}

	/** 끝난 실험의 결과. 처음 보면 MissionResultChecked (결과 확인 별사탕) */
	@Transactional
	public ResultView result(long userId, long id) {
		var context = prepare(userId);
		var mission = found(userId, id);
		if (!mission.getStatus().ended()) {
			throw new GlucomateException(MissionErrorCode.MISSION_INVALID_STATE);
		}
		var active = mission.toActive(settings.defaultDays());
		var read = readForMission(mission);
		MissionResult result = resultJudge.judge(active, judge.progress(active, read, context.zone()), read,
				context.zone());
		var now = clock.instant();
		if (mission.checkResult(now)) {
			events.publishEvent(new MissionResultChecked(userId, mission.getId(), now));
		}
		return new ResultView(mission.getId(), mission.getStatus().name(),
				mission.target().template().comparison().name(), result.verdict().name(), result.baseline(),
				result.result(), result.performedDays(), mission.getTargetCount(), result.message());
	}

	private Context prepare(long userId) {
		lock.lock(userId);
		var zone = userService.zoneOf(userId);
		var now = clock.instant();
		var today = LocalDate.ofInstant(now, zone);
		progress.refreshLocked(userId);
		suggestions.expireAndFill(userId, today, now);
		return new Context(zone, today);
	}

	private void start(UserMission mission, ZoneId zone) {
		var now = clock.instant();
		var target = mission.target();
		var read = records.read(mission.getUserId(), now.minus(Duration.ofDays(settings.baselineWindowDays())), now);
		mission.start(now, zone, settings.defaultDays(), judge.usualCarbs(target, read, now),
				resultJudge.baseline(target, read, now));
	}

	private void requireRoom(long userId) {
		if (missions.countByUserIdAndStatus(userId, MissionStatus.IN_PROGRESS) >= settings.maxConcurrent()) {
			throw new GlucomateException(MissionErrorCode.MISSION_LIMIT_EXCEEDED);
		}
	}

	/** 기준선 기간부터 마지막 날 다음 날까지 */
	private MissionRecords readForMission(UserMission mission) {
		return records.read(mission.getUserId(),
				mission.getStartsAt().minus(Duration.ofDays(settings.baselineWindowDays())),
				mission.getEndsAt().plus(Duration.ofDays(MissionResultJudge.NEXT_DAY)));
	}

	private UserMission found(long userId, long id) {
		return missions.findByIdAndUserId(id, userId).orElseThrow(() -> new GlucomateException(CommonErrorCode.NOT_FOUND));
	}

	private MissionView viewOf(UserMission m, LocalDate today) {
		var target = m.target();
		var template = target.template();
		LocalDate endDate = m.getStartDate() == null ? null : m.getStartDate().plusDays(settings.defaultDays() - 1L);
		Integer dayNumber = m.getStatus() == MissionStatus.IN_PROGRESS
				? (int) java.time.temporal.ChronoUnit.DAYS.between(m.getStartDate(), today) + 1 : null;
		return new MissionView(m.getId(), template.code(), m.getTitle(), m.getReason(), m.getStatus().name(),
				target.mealType() == null ? null : target.mealType().name(), target.label(), template.linksMeal(),
				template.comparison().name(), m.getTargetCount(), settings.defaultDays(), m.getSuccessCount(), m.getStartDate(), endDate,
				dayNumber, m.baseline(), m.getResultCheckedAt() != null, m.getInsightId());
	}

	private record Context(ZoneId zone, LocalDate today) {
	}

	/**
	 * @param targetMealType 대상 끼니, 없으면 아침 · 점심 · 저녁 모두
	 * @param targetLabel 대상 메뉴 · 시간대 이름
	 * @param linksMeal 식사 적기에서 '실험에 넣기'를 보여 줄 실험인지
	 * @param comparison RISE · FASTING · HABIT
	 * @param periodDays 실험 기간 (설정 mission.default-days)
	 * @param dayNumber 진행 중이면 오늘이 몇 일째
	 * @param baseline 평소 값 (제안 · 시작 때 계산), 기록 습관 실험은 null
	 */
	public record MissionView(long id, String templateCode, String title, String reason, String status,
			String targetMealType, String targetLabel, boolean linksMeal, String comparison, int targetCount,
			int periodDays, int successCount, LocalDate startDate, LocalDate endDate, Integer dayNumber, Stat baseline,
			boolean resultChecked, Long insightId) {
	}

	public record MissionDetail(MissionView mission, List<DayView> days, List<MealView> meals) {
	}

	public record DayView(LocalDate date, boolean performed) {
	}

	/** riseMgDl은 식전 · 식후 짝이 모두 있을 때만 */
	public record MealView(long mealId, LocalDate date, String menuText, Integer riseMgDl) {
	}

	public record ResultView(long missionId, String status, String comparison, String verdict, Stat baseline,
			Stat result, int performedDays, int targetCount, String message) {
	}

}
