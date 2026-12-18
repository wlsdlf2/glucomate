package com.glucomate.record.favorite;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** 정규화한 메뉴 이름 하나 (com.glucomate.record.domain.meal.MenuName) */
@Entity
@Table(name = "favorite_menus")
public class FavoriteMenu {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false)
	private Long userId;

	@Column(nullable = false)
	private String nameKey;

	@Column(nullable = false)
	private String displayName;

	@Column(nullable = false)
	private Instant createdAt;

	@Column(nullable = false)
	private Instant updatedAt;

	protected FavoriteMenu() {
	}

	public static FavoriteMenu create(long userId, String nameKey, String displayName, Instant now) {
		var menu = new FavoriteMenu();
		menu.userId = userId;
		menu.nameKey = nameKey;
		menu.displayName = displayName;
		menu.createdAt = now;
		menu.updatedAt = now;
		return menu;
	}

	/** 보이는 이름은 가장 최근에 적은 대로 */
	public void rename(String displayName, Instant now) {
		if (!this.displayName.equals(displayName)) {
			this.displayName = displayName;
			this.updatedAt = now;
		}
	}

	public Long getId() {
		return id;
	}

	public String getDisplayName() {
		return displayName;
	}

}
