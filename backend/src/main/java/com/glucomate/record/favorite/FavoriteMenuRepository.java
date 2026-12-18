package com.glucomate.record.favorite;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface FavoriteMenuRepository extends JpaRepository<FavoriteMenu, Long> {

	Optional<FavoriteMenu> findByUserIdAndNameKey(Long userId, String nameKey);

	/** 지워지지 않은 식사에서 많이 먹은 순, 같으면 최근에 먹은 순 */
	@Query("""
			select new com.glucomate.record.favorite.FavoriteMenuRepository$Usage(f.id, f.displayName, count(m), max(m.eatenAt))
			from FavoriteMenu f join MealRecord m on m.favoriteMenuId = f.id
			where f.userId = :userId and m.userId = :userId and m.deletedAt is null
			group by f.id, f.displayName
			order by count(m) desc, max(m.eatenAt) desc, f.id desc
			""")
	List<Usage> findUsage(Long userId, Limit limit);

	record Usage(long id, String name, long count, Instant lastEatenAt) {
	}

}
