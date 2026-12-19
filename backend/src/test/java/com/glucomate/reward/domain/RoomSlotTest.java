package com.glucomate.reward.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@DisplayName("방 슬롯 규칙")
class RoomSlotTest {

	@ParameterizedTest(name = "{0} 슬롯에 {1} 아이템 → {2}")
	@CsvSource({ "WALLPAPER, WALLPAPER, true", "RUG, RUG, true", "WALL_LEFT, WALL, true", "FLOOR_LEFT, FLOOR, true",
			"FLOOR_RIGHT, FLOOR, true", "FLOOR_LEFT, WALL, false", "WALL_LEFT, FLOOR, false", "RUG, WALLPAPER, false",
			"WALLPAPER, RUG, false" })
	@DisplayName("아이템은 놓일 자리 종류가 맞는 슬롯에만 놓인다 (바닥 소품은 왼쪽 · 오른쪽 바닥 어디든)")
	void accepts(RoomSlot slot, String slotType, boolean expected) {
		assertThat(slot.accepts(slotType)).isEqualTo(expected);
	}

	@Test
	@DisplayName("모르는 슬롯 이름은 없음으로 본다 (대소문자 구분)")
	void unknownSlot() {
		assertThat(RoomSlot.from("FLOOR_LEFT")).isEqualTo(Optional.of(RoomSlot.FLOOR_LEFT));
		assertThat(RoomSlot.from("SHELF")).isEmpty();
		assertThat(RoomSlot.from("floor_left")).isEmpty();
	}

}
