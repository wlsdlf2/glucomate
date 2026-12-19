package com.glucomate.reward.application;

import java.sql.Timestamp;
import java.time.Clock;
import java.util.List;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.glucomate.common.error.CommonErrorCode;
import com.glucomate.common.error.GlucomateException;
import com.glucomate.reward.RewardErrorCode;
import com.glucomate.reward.domain.RoomSlot;

/** 방 배치: 가진 아이템을 맞는 슬롯에 놓고 · 바꾸고 · 뺀다 */
@Service
public class RoomService {

	private final JdbcTemplate jdbc;

	private final Clock clock;

	RoomService(JdbcTemplate jdbc, Clock clock) {
		this.jdbc = jdbc;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	public RoomView room(long userId) {
		var placements = jdbc.query("""
				select p.slot, p.item_code from room_placements p join room_items i on i.code = p.item_code
				where p.user_id = ? order by i.sort_order""",
				(rs, n) -> new Placement(rs.getString("slot"), rs.getString("item_code")), userId);
		var owned = jdbc.query("""
				select i.code, i.kind, i.name, i.slot_type, i.asset_key
				from user_items u join room_items i on i.code = u.item_code
				where u.user_id = ? order by i.sort_order""",
				(rs, n) -> new OwnedItem(rs.getString("code"), rs.getString("kind"), rs.getString("name"),
						rs.getString("slot_type"), rs.getString("asset_key")),
				userId);
		return new RoomView(placements, owned);
	}

	/** 같은 슬롯의 아이템은 바꾸고, 다른 슬롯에 놓여 있던 같은 아이템은 옮긴다 */
	@Transactional
	public RoomView place(long userId, String slotName, String itemCode) {
		var slot = RoomSlot.from(slotName).orElseThrow(RoomService::invalid);
		var slotTypes = jdbc.queryForList("""
				select i.slot_type from user_items u join room_items i on i.code = u.item_code
				where u.user_id = ? and u.item_code = ?""", String.class, userId, itemCode);
		if (slotTypes.isEmpty()) {
			throw new GlucomateException(RewardErrorCode.ITEM_NOT_OWNED);
		}
		if (!slot.accepts(slotTypes.getFirst())) {
			throw invalid();
		}
		jdbc.update("delete from room_placements where user_id = ? and item_code = ? and slot <> ?", userId, itemCode,
				slot.name());
		jdbc.update("""
				insert into room_placements (user_id, slot, item_code, updated_at) values (?, ?, ?, ?)
				on conflict (user_id, slot) do update set item_code = excluded.item_code, updated_at = excluded.updated_at""",
				userId, slot.name(), itemCode, Timestamp.from(clock.instant()));
		return room(userId);
	}

	@Transactional
	public void clear(long userId, String slotName) {
		var slot = RoomSlot.from(slotName).orElseThrow(RoomService::invalid);
		jdbc.update("delete from room_placements where user_id = ? and slot = ?", userId, slot.name());
	}

	private static GlucomateException invalid() {
		return new GlucomateException(CommonErrorCode.VALIDATION_FAILED);
	}

	public record RoomView(List<Placement> placements, List<OwnedItem> owned) {
	}

	public record Placement(String slot, String itemCode) {
	}

	public record OwnedItem(String code, String kind, String name, String slotType, String assetKey) {
	}

}
