package com.glucomate.record.application;

import java.time.Instant;
import java.util.List;

import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.glucomate.record.domain.meal.MenuName;
import com.glucomate.record.favorite.FavoriteMenu;
import com.glucomate.record.favorite.FavoriteMenuRepository;
import com.glucomate.record.meal.MealRecord;

/**
 * 즐겨찾기 메뉴: 식사 메뉴를 정규화한 이름으로 자동으로 묶는다 (docs/decisions.md).
 */
@Service
public class FavoriteMenuService {

	/** 식사 적기 화면의 메뉴 칩 수 */
	static final int LIST_LIMIT = 20;

	private final FavoriteMenuRepository favorites;

	FavoriteMenuService(FavoriteMenuRepository favorites) {
		this.favorites = favorites;
	}

	/**
	 * 식사의 메뉴로 즐겨찾기를 찾거나 만들어 연결하고, 메뉴가 없으면 연결을 끊는다. 같은 사용자의 기록 쓰기는 잠금
	 * (RecordWriteLock) 안에서 오므로 찾기 · 만들기가 겹치지 않는다.
	 */
	void link(MealRecord meal, Instant now) {
		var key = MenuName.keyOf(meal.getMenuText());
		if (key.isEmpty()) {
			meal.linkFavoriteMenu(null);
			return;
		}
		var name = meal.getMenuText().strip();
		var favorite = favorites.findByUserIdAndNameKey(meal.getUserId(), key.get())
			.orElseGet(() -> favorites.save(FavoriteMenu.create(meal.getUserId(), key.get(), name, now)));
		favorite.rename(name, now);
		meal.linkFavoriteMenu(favorite.getId());
	}

	/** 지워지지 않은 식사에서 많이 먹은 순(같으면 최근 순) 최대 20개 */
	@Transactional(readOnly = true)
	public List<FavoriteMenuView> list(long userId) {
		return favorites.findUsage(userId, Limit.of(LIST_LIMIT))
			.stream()
			.map(usage -> new FavoriteMenuView(usage.id(), usage.name(), usage.count(), usage.lastEatenAt()))
			.toList();
	}

	public record FavoriteMenuView(long id, String name, long count, Instant lastEatenAt) {
	}

}
