package com.glucomate.reward.web;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.glucomate.common.security.CurrentUserId;
import com.glucomate.reward.application.RoomService;
import com.glucomate.reward.application.RoomService.RoomView;
import com.glucomate.reward.application.ShopService;
import com.glucomate.reward.application.ShopService.ShopItem;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

@RestController
class ShopRoomController {

	private final ShopService shop;

	private final RoomService room;

	ShopRoomController(ShopService shop, RoomService room) {
		this.shop = shop;
		this.room = room;
	}

	@GetMapping("/shop/items")
	ItemsResponse items(@CurrentUserId Long userId) {
		return new ItemsResponse(shop.items(userId));
	}

	/** 같은 clientRequestId로 다시 보내면 200과 같은 결과 (API 명세 '멱등 키') */
	@PostMapping("/shop/purchases")
	ResponseEntity<PurchaseResponse> purchase(@CurrentUserId Long userId, @Valid @RequestBody PurchaseRequest request) {
		var result = shop.purchase(userId, request.itemCode(), request.clientRequestId());
		return ResponseEntity.status(result.created() ? HttpStatus.CREATED : HttpStatus.OK)
			.body(new PurchaseResponse(result.itemCode(), result.price(), result.balance()));
	}

	@GetMapping("/room")
	RoomView room(@CurrentUserId Long userId) {
		return room.room(userId);
	}

	@PutMapping("/room/placements/{slot}")
	RoomView place(@CurrentUserId Long userId, @PathVariable String slot, @Valid @RequestBody PlaceRequest request) {
		return room.place(userId, slot, request.itemCode());
	}

	@DeleteMapping("/room/placements/{slot}")
	ResponseEntity<Void> clear(@CurrentUserId Long userId, @PathVariable String slot) {
		room.clear(userId, slot);
		return ResponseEntity.noContent().build();
	}

	record ItemsResponse(List<ShopItem> items) {
	}

	record PurchaseRequest(@NotBlank String itemCode, @NotNull UUID clientRequestId) {
	}

	record PurchaseResponse(String itemCode, int price, int balance) {
	}

	record PlaceRequest(@NotBlank String itemCode) {
	}

}
