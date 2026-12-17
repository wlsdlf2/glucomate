package com.glucomate.record.meal;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import com.glucomate.record.domain.meal.CarbsLevel;
import com.glucomate.record.domain.meal.MealInput;
import com.glucomate.record.domain.meal.MealSource;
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

	private Instant postMealAlarmAt;

	@Column(nullable = false)
	private Long postMealAlarmSeq;

	@Column(nullable = false)
	private Instant recordedAt;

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
	 * 새 식사 기록. 식후 알림이 있으면 알림 상태를 처음 바꾼 것으로 보고 순번 1, 없으면 0.
	 */
	public static MealRecord create(long userId, UUID clientRequestId, MealInput input, Instant postMealAlarmAt,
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
		record.postMealAlarmAt = postMealAlarmAt;
		record.postMealAlarmSeq = postMealAlarmAt != null ? 1L : 0L;
		record.recordedAt = recordedAt;
		record.createdAt = now;
		record.updatedAt = now;
		return record;
	}

	/**
	 * 같은 clientRequestId로 다시 온 요청이 처음과 같은 내용인지. 시각은 순간으로 비교하고,
	 * 서버가 기본값을 채우는 source(APP) · recordedAt(받은 시각)은 요청에 있을 때만 비교한다.
	 */
	public boolean sameContentAs(MealInput input) {
		return mealType == input.mealType()
				&& eatenAt.equals(input.eatenAt())
				&& Objects.equals(menuText, input.menuText())
				&& Objects.equals(carbsG, input.carbsG())
				&& carbsLevel == input.carbsLevel()
				&& (input.source() == null || source == input.source())
				&& (input.recordedAt() == null || recordedAt.equals(input.recordedAt()));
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
