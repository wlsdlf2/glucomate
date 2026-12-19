package com.glucomate.reward.application;

import java.sql.Date;
import java.sql.Timestamp;
import java.time.Clock;
import java.util.List;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.glucomate.common.error.GlucomateException;
import com.glucomate.reward.RewardErrorCode;
import com.glucomate.user.UserService;

/** 상점: 아이템 목록 · 구매. 구매는 원장에 PURCHASE −가격으로 남기고 지갑을 잠근 채 잔액을 확인한다 */
@Service
public class ShopService {

	/** 원장의 구매 사유 (지급이 아니라 RewardReason에는 없다) */
	static final String PURCHASE = "PURCHASE";

	private final JdbcTemplate jdbc;

	private final RewardGrantService grants;

	private final UserService users;

	private final Clock clock;

	ShopService(JdbcTemplate jdbc, RewardGrantService grants, UserService users, Clock clock) {
		this.jdbc = jdbc;
		this.grants = grants;
		this.users = users;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	public List<ShopItem> items(long userId) {
		return jdbc.query("""
				select i.code, i.kind, i.name, i.price, i.slot_type, i.asset_key, (u.id is not null) as owned
				from room_items i left join user_items u on u.item_code = i.code and u.user_id = ?
				where i.active order by i.sort_order""",
				(rs, n) -> new ShopItem(rs.getString("code"), rs.getString("kind"), rs.getString("name"),
						rs.getInt("price"), rs.getString("slot_type"), rs.getString("asset_key"),
						rs.getBoolean("owned")),
				userId);
	}

	/**
	 * 같은 요청 ID · 같은 아이템이면 이미 한 구매를 돌려준다 (created = false), 다른 아이템이면 409.
	 * 다시 보낸 응답의 잔액은 구매 당시가 아니라 지금 잔액이다 (앱이 그대로 화면에 보여 주므로)
	 */
	@Transactional
	public PurchaseResult purchase(long userId, String itemCode, UUID clientRequestId) {
		grants.lockWallet(userId);
		var key = PURCHASE + ":" + clientRequestId;
		var previous = jdbc.queryForList(
				"select detail, amount from reward_ledger where user_id = ? and idempotency_key = ?", userId, key);
		if (!previous.isEmpty()) {
			var row = previous.getFirst();
			if (!itemCode.equals(row.get("detail"))) {
				throw new GlucomateException(RewardErrorCode.IDEMPOTENCY_KEY_CONFLICT);
			}
			return new PurchaseResult(itemCode, -((Integer) row.get("amount")), balance(userId), false);
		}
		var prices = jdbc.queryForList("select price from room_items where code = ? and active", Integer.class,
				itemCode);
		if (prices.isEmpty()) {
			throw new GlucomateException(RewardErrorCode.ITEM_NOT_AVAILABLE);
		}
		int price = prices.getFirst();
		if (Boolean.TRUE.equals(jdbc.queryForObject(
				"select exists(select 1 from user_items where user_id = ? and item_code = ?)", Boolean.class, userId,
				itemCode))) {
			throw new GlucomateException(RewardErrorCode.ITEM_ALREADY_OWNED);
		}
		int balance = balance(userId);
		if (balance < price) {
			throw new GlucomateException(RewardErrorCode.INSUFFICIENT_BALANCE);
		}
		var now = clock.instant();
		var today = now.atZone(users.zoneOf(userId)).toLocalDate();
		long ledgerId = jdbc.queryForObject("""
				insert into reward_ledger (user_id, amount, reason, detail, source_type, idempotency_key, local_date, created_at)
				values (?, ?, ?, ?, 'ITEM', ?, ?, ?) returning id""", Long.class, userId, -price, PURCHASE, itemCode, key,
				Date.valueOf(today), Timestamp.from(now));
		jdbc.update("insert into user_items (user_id, item_code, ledger_id, acquired_at) values (?, ?, ?, ?)", userId,
				itemCode, ledgerId, Timestamp.from(now));
		jdbc.update("update user_wallets set balance = ?, version = version + 1, updated_at = ? where user_id = ?",
				balance - price, Timestamp.from(now), userId);
		return new PurchaseResult(itemCode, price, balance - price, true);
	}

	private int balance(long userId) {
		return jdbc.queryForObject("select balance from user_wallets where user_id = ?", Integer.class, userId);
	}

	public record ShopItem(String code, String kind, String name, int price, String slotType, String assetKey,
			boolean owned) {
	}

	public record PurchaseResult(String itemCode, int price, int balance, boolean created) {
	}

}
