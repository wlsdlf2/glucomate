package com.glucomate.record.web;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import com.glucomate.common.security.CurrentUserId;
import com.glucomate.record.application.FavoriteMenuService;
import com.glucomate.record.application.FavoriteMenuService.FavoriteMenuView;

@RestController
class FavoriteMenuController {

	private final FavoriteMenuService favoriteMenuService;

	FavoriteMenuController(FavoriteMenuService favoriteMenuService) {
		this.favoriteMenuService = favoriteMenuService;
	}

	@GetMapping("/favorite-menus")
	FavoriteMenusResponse list(@CurrentUserId Long userId) {
		return new FavoriteMenusResponse(favoriteMenuService.list(userId));
	}

	record FavoriteMenusResponse(List<FavoriteMenuView> items) {
	}

}
