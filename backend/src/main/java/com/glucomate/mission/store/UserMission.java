package com.glucomate.mission.store;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import com.glucomate.mission.domain.ActiveMission;
import com.glucomate.mission.domain.CarbsLevel;
import com.glucomate.mission.domain.HourRange;
import com.glucomate.mission.domain.MealKind;
import com.glucomate.mission.domain.MissionPeriod;
import com.glucomate.mission.domain.MissionPlan;
import com.glucomate.mission.domain.MissionStatus;
import com.glucomate.mission.domain.MissionTarget;
import com.glucomate.mission.domain.MissionTemplate;
import com.glucomate.mission.domain.Stat;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** 실험 하나 (제안 · 진행 · 끝). 잠금은 사용자 단위 비관적 잠금으로 해서 version을 두지 않는다 */
@Entity
@Table(name = "user_missions")
public class UserMission {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false)
	private Long userId;

	@Column(nullable = false)
	private String templateCode;

	private Long insightId;

	@Column(nullable = false)
	private String title;

	@Column(nullable = false)
	private String reason;

	@Enumerated(EnumType.STRING)
	private MealKind targetMealType;

	private String targetKey;

	private String targetLabel;

	@JdbcTypeCode(SqlTypes.SMALLINT)
	private Integer slotFromHour;

	@JdbcTypeCode(SqlTypes.SMALLINT)
	private Integer slotToHour;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private MissionStatus status;

	@Enumerated(EnumType.STRING)
	private CarbsLevel usualCarbsLevel;

	@JdbcTypeCode(SqlTypes.SMALLINT)
	private Integer baselineAvg;

	@JdbcTypeCode(SqlTypes.SMALLINT)
	private Integer baselineCount;

	@JdbcTypeCode(SqlTypes.SMALLINT)
	@Column(nullable = false)
	private Integer targetCount;

	@JdbcTypeCode(SqlTypes.SMALLINT)
	@Column(nullable = false)
	private Integer successCount;

	@Column(nullable = false)
	private LocalDate suggestedOn;

	private LocalDate startDate;

	private Instant startsAt;

	private Instant endsAt;

	private Instant resultCheckedAt;

	@Column(nullable = false)
	private Instant createdAt;

	@Column(nullable = false)
	private Instant updatedAt;

	protected UserMission() {
	}

	/** 새 제안 */
	public static UserMission suggest(long userId, MissionPlan plan, String title, Stat baseline, LocalDate today,
			Instant now) {
		var mission = new UserMission();
		mission.userId = userId;
		var target = plan.target();
		mission.templateCode = target.template().code();
		mission.insightId = plan.insightId();
		mission.title = title;
		mission.reason = plan.reason();
		mission.targetMealType = target.mealType();
		mission.targetKey = target.key();
		mission.targetLabel = target.label();
		mission.slotFromHour = target.slot() == null ? null : target.slot().from();
		mission.slotToHour = target.slot() == null ? null : target.slot().to();
		mission.status = MissionStatus.SUGGESTED;
		mission.setBaseline(baseline);
		mission.targetCount = plan.targetCount();
		mission.successCount = 0;
		mission.suggestedOn = today;
		mission.createdAt = now;
		mission.updatedAt = now;
		return mission;
	}

	/** 한 주 더: 같은 대상 · 문구 · 목표로 새 실험 (제안한 날은 처음 제안의 날: 오늘 제안 수에 세지 않게) */
	public static UserMission retryOf(UserMission source, Instant now) {
		var mission = new UserMission();
		mission.userId = source.userId;
		mission.templateCode = source.templateCode;
		mission.insightId = source.insightId;
		mission.title = source.title;
		mission.reason = source.reason;
		mission.targetMealType = source.targetMealType;
		mission.targetKey = source.targetKey;
		mission.targetLabel = source.targetLabel;
		mission.slotFromHour = source.slotFromHour;
		mission.slotToHour = source.slotToHour;
		mission.status = MissionStatus.SUGGESTED;
		mission.targetCount = source.targetCount;
		mission.successCount = 0;
		mission.suggestedOn = source.suggestedOn;
		mission.createdAt = now;
		mission.updatedAt = now;
		return mission;
	}

	/** 시작 (수락 · 한 주 더): 시작일이 1일째, 끝 시각은 마지막 날 다음 날 0시(사용자 현지) */
	public void start(Instant now, ZoneId zone, int days, CarbsLevel usualCarbs, Stat baseline) {
		status = MissionStatus.IN_PROGRESS;
		startsAt = now;
		startDate = LocalDate.ofInstant(now, zone);
		endsAt = startDate.plusDays(days).atStartOfDay(zone).toInstant();
		usualCarbsLevel = usualCarbs;
		setBaseline(baseline);
		successCount = 0;
		updatedAt = now;
	}

	/** 진행을 다시 계산한 결과 */
	public void progress(int performedDays, MissionStatus newStatus, Instant now) {
		if (successCount != performedDays || status != newStatus) {
			successCount = performedDays;
			status = newStatus;
			updatedAt = now;
		}
	}

	public void changeStatus(MissionStatus newStatus, Instant now) {
		status = newStatus;
		updatedAt = now;
	}

	/** 결과를 처음 봤으면 참 */
	public boolean checkResult(Instant now) {
		if (resultCheckedAt != null) {
			return false;
		}
		resultCheckedAt = now;
		updatedAt = now;
		return true;
	}

	public MissionTarget target() {
		var slot = slotFromHour == null ? null : new HourRange(slotFromHour, slotToHour);
		return new MissionTarget(MissionTemplate.ofCode(templateCode), targetMealType, targetKey, targetLabel, slot);
	}

	/** 판정용 (시작한 실험만) */
	public ActiveMission toActive(int days) {
		return new ActiveMission(id, target(), usualCarbsLevel, startsAt, new MissionPeriod(startDate, days),
				targetCount);
	}

	public Stat baseline() {
		return baselineCount == null ? null : new Stat(baselineAvg, baselineCount);
	}

	private void setBaseline(Stat baseline) {
		baselineAvg = baseline == null ? null : baseline.average();
		baselineCount = baseline == null ? null : baseline.count();
	}

	public Long getId() {
		return id;
	}

	public Long getUserId() {
		return userId;
	}

	public Long getInsightId() {
		return insightId;
	}

	public String getTitle() {
		return title;
	}

	public String getReason() {
		return reason;
	}

	public MissionStatus getStatus() {
		return status;
	}

	public int getTargetCount() {
		return targetCount;
	}

	public int getSuccessCount() {
		return successCount;
	}

	public LocalDate getSuggestedOn() {
		return suggestedOn;
	}

	public LocalDate getStartDate() {
		return startDate;
	}

	public Instant getStartsAt() {
		return startsAt;
	}

	public Instant getEndsAt() {
		return endsAt;
	}

	public Instant getResultCheckedAt() {
		return resultCheckedAt;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}

}
