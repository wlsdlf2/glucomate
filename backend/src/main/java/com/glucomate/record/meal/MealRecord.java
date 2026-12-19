package com.glucomate.record.meal;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.OptimisticLock;
import org.hibernate.type.SqlTypes;

import com.glucomate.record.domain.meal.CarbsLevel;
import com.glucomate.record.domain.meal.MealInput;
import com.glucomate.record.domain.meal.MealSource;
import com.glucomate.record.domain.meal.PostMealAlarm;
import com.glucomate.record.domain.meal.MealType;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

@Entity
@Table(name = "meal_records")
public class MealRecord {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false)
	private Long userId;

	@Column(nullable = false)
	private UUID clientRequestId;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private MealType mealType;

	@Column(nullable = false)
	private Instant eatenAt;

	private String menuText;

	// 기본 이름 규칙은 carbsG를 carbsg로 바꾸므로 직접 지정한다
	@JdbcTypeCode(SqlTypes.SMALLINT)
	@Column(name = "carbs_g")
	private Integer carbsG;

	@Enumerated(EnumType.STRING)
	private CarbsLevel carbsLevel;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private MealSource source;

	/** 메뉴를 정규화한 즐겨찾기 (메뉴가 없으면 없음). 메뉴에서 정해지므로 version과 상관없다 */
	@OptimisticLock(excluded = true)
	private Long favoriteMenuId;

	// 식후 알림은 다른 기록(혈당 · 운동)의 요청에서도 바뀐다. 사용자가 고친 내용이 아니므로 version을 올리지 않는다
	// (혈당을 기록한 뒤 미리 읽어 둔 식사를 고쳐도 409가 되지 않게, docs/decisions.md)
	@OptimisticLock(excluded = true)
	private Instant postMealAlarmAt;

	@OptimisticLock(excluded = true)
	@Column(nullable = false)
	private Long postMealAlarmSeq;

	@Column(nullable = false)
	private Instant recordedAt;

	/** 식사를 넣은 실험 (식사 적기의 '실험에 넣기'). 만들 때만 정하고 수정으로 바꾸지 않는다 */
	private Long missionId;

	@Version
	@Column(nullable = false)
	private Long version;

	@Column(nullable = false)
	private Instant createdAt;

	@Column(nullable = false)
	private Instant updatedAt;

	private Instant deletedAt;

	protected MealRecord() {
	}

	/**
	 * 새 식사 기록. 식후 알림은 없음 · 순번 0으로 시작하고, 저장 뒤 페어링 결과와 함께 계산한다 (알림이 생기면 순번 1).
	 */
	public static MealRecord create(long userId, UUID clientRequestId, MealInput input, Long missionId,
			Instant recordedAt, Instant now) {
		var record = new MealRecord();
		record.userId = userId;
		record.clientRequestId = clientRequestId;
		record.mealType = input.mealType();
		record.eatenAt = input.eatenAt();
		record.menuText = input.menuText();
		record.carbsG = input.carbsG();
		record.carbsLevel = input.carbsLevel();
		record.source = input.source() != null ? input.source() : MealSource.APP;
		record.postMealAlarmAt = null;
		record.postMealAlarmSeq = 0L;
		record.recordedAt = recordedAt;
		record.missionId = missionId;
		record.createdAt = now;
		record.updatedAt = now;
		return record;
	}

	/**
	 * 같은 clientRequestId로 다시 온 요청이 처음과 같은 내용인지. 시각은 순간으로 비교하고,
	 * 서버가 기본값을 채우는 source(APP) · recordedAt(받은 시각)은 요청에 있을 때만 비교한다. 넣은 실험도 같아야 한다.
	 */
	public boolean sameContentAs(MealInput input, Long missionId) {
		return mealType == input.mealType()
				&& eatenAt.equals(input.eatenAt())
				&& Objects.equals(menuText, input.menuText())
				&& Objects.equals(carbsG, input.carbsG())
				&& carbsLevel == input.carbsLevel()
				&& (input.source() == null || source == input.source())
				&& (input.recordedAt() == null || recordedAt.equals(input.recordedAt()))
				&& Objects.equals(this.missionId, missionId);
	}

	/**
	 * 수정 가능한 항목(끼니 · 식사 시각 · 메뉴 · 탄수화물)을 바꾼다. source · recordedAt · 알림 상태는 그대로.
	 */
	public void update(MealInput input, Instant now) {
		mealType = input.mealType();
		eatenAt = input.eatenAt();
		menuText = input.menuText();
		carbsG = input.carbsG();
		carbsLevel = input.carbsLevel();
		updatedAt = now;
	}

	/** 지금의 식후 알림 상태 */
	public PostMealAlarm alarm() {
		return new PostMealAlarm(postMealAlarmAt, postMealAlarmSeq);
	}

	public void changeAlarm(PostMealAlarm alarm) {
		postMealAlarmAt = alarm.alarmAt();
		postMealAlarmSeq = alarm.sequence();
	}

	/** 삭제 (soft delete). 행은 남기고 조회 · 수정 대상에서 뺀다 */
	public void delete(Instant now) {
		deletedAt = now;
		updatedAt = now;
	}

	public void linkFavoriteMenu(Long favoriteMenuId) {
		this.favoriteMenuId = favoriteMenuId;
	}

	public Long getMissionId() {
		return missionId;
	}

	public Long getFavoriteMenuId() {
		return favoriteMenuId;
	}

	public boolean isDeleted() {
		return deletedAt != null;
	}

	public Long getVersion() {
		return version;
	}

	public Long getId() {
		return id;
	}

	public Long getUserId() {
		return userId;
	}

	public MealType getMealType() {
		return mealType;
	}

	public Instant getEatenAt() {
		return eatenAt;
	}

	public String getMenuText() {
		return menuText;
	}

	public Integer getCarbsG() {
		return carbsG;
	}

	public CarbsLevel getCarbsLevel() {
		return carbsLevel;
	}

	public MealSource getSource() {
		return source;
	}

	public Instant getPostMealAlarmAt() {
		return postMealAlarmAt;
	}

	public Long getPostMealAlarmSeq() {
		return postMealAlarmSeq;
	}

	public Instant getRecordedAt() {
		return recordedAt;
	}

}
