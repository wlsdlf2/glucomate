package com.glucomate.record.pairing;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface MealGlucosePairRepository extends JpaRepository<MealGlucosePairRecord, Long> {

	/** 이 혈당들을 식후 값으로 쓰는 식사. 삭제한 식사의 짝은 지우므로 남아 있지 않다 */
	@Query("""
			select new com.glucomate.record.pairing.PairedMeal(p.afterGlucoseId, p.mealRecordId, m.eatenAt)
			from MealGlucosePairRecord p join com.glucomate.record.meal.MealRecord m on m.id = p.mealRecordId
			where p.afterGlucoseId in :glucoseIds""")
	List<PairedMeal> findPairedMeals(Collection<Long> glucoseIds);

}
