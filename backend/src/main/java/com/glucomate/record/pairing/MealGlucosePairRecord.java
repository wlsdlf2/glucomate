package com.glucomate.record.pairing;

import java.time.Instant;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import org.springframework.data.domain.Persistable;

import com.glucomate.record.domain.pairing.PairState;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;

/**
 * 식사 하나의 짝. ID는 식사 ID라서 새 행인지를 직접 알려 준다 (저장 전에 조회하지 않게).
 */
@Entity
@Table(name = "meal_glucose_pairs")
public class MealGlucosePairRecord implements Persistable<Long> {

	@Id
	private Long mealRecordId;

	private Long beforeGlucoseId;

	@Column(nullable = false)
	private Long afterGlucoseId;

	@JdbcTypeCode(SqlTypes.SMALLINT)
	private Integer riseMgDl;

	@Column(nullable = false)
	private boolean exerciseAfterMeal;

	@Column(nullable = false)
	private boolean otherMealBetween;

	@Column(nullable = false)
	private Instant computedAt;

	@Transient
	private boolean isNew;

	protected MealGlucosePairRecord() {
	}

	public static MealGlucosePairRecord create(long mealRecordId, PairState state, Instant now) {
		var record = new MealGlucosePairRecord();
		record.mealRecordId = mealRecordId;
		record.isNew = true;
		record.apply(state, now);
		return record;
	}

	public void apply(PairState state, Instant now) {
		beforeGlucoseId = state.beforeGlucoseId();
		afterGlucoseId = state.afterGlucoseId();
		riseMgDl = state.riseMgDl();
		exerciseAfterMeal = state.exerciseAfterMeal();
		otherMealBetween = state.otherMealBetween();
		computedAt = now;
	}

	public PairState state() {
		return new PairState(beforeGlucoseId, afterGlucoseId, riseMgDl, exerciseAfterMeal, otherMealBetween);
	}

	@PostLoad
	@PostPersist
	void markNotNew() {
		isNew = false;
	}

	@Override
	public Long getId() {
		return mealRecordId;
	}

	@Override
	public boolean isNew() {
		return isNew;
	}

}
