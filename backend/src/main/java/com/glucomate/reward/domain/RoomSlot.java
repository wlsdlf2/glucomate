package com.glucomate.reward.domain;

import java.util.Arrays;
import java.util.Optional;

/** 방의 정해진 자리. 아이템은 놓일 자리 종류(slot_type)가 맞는 슬롯에만 놓인다 (자유 배치는 2차) */
public enum RoomSlot {

	WALLPAPER("WALLPAPER"), RUG("RUG"), WALL_LEFT("WALL"), FLOOR_LEFT("FLOOR"), FLOOR_RIGHT("FLOOR");

	private final String slotType;

	RoomSlot(String slotType) {
		this.slotType = slotType;
	}

	public boolean accepts(String itemSlotType) {
		return slotType.equals(itemSlotType);
	}

	public static Optional<RoomSlot> from(String name) {
		return Arrays.stream(values()).filter(slot -> slot.name().equals(name)).findFirst();
	}

}
