package com.glucomate.reward;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.sql.Date;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;

import org.awaitility.Awaitility;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import com.glucomate.support.IntegrationTest;
import com.glucomate.support.TestClock;
import com.glucomate.support.TestUsers;

@IntegrationTest
@AutoConfigureMockMvc
@DisplayName("상점 · 구매 · 방 배치")
class ShopRoomIntegrationTest {

	static final Instant NOW = Instant.parse("2026-12-16T00:00:00Z");

	/** 시작 선물 */
	static final int WELCOME = 10;

	@Autowired
	MockMvc mockMvc;

	@Autowired
	TestClock clock;

	@Autowired
	JdbcTemplate jdbc;

	String access;

	long userId;

	@BeforeEach
	void setUp() throws Exception {
		clock.setInstant(NOW);
		access = new TestUsers(mockMvc).consented();
		userId = jdbc.queryForObject("select max(id) from users", Long.class);
		Awaitility.await()
			.atMost(Duration.ofSeconds(5))
			.until(() -> jdbc.queryForObject(
					"select count(*) from reward_ledger where user_id = ? and idempotency_key = 'WELCOME'", Integer.class,
					userId) == 1);
	}

	@Nested
	@DisplayName("GET /shop/items")
	class Items {

		@Test
		@DisplayName("판매 중인 아이템을 정렬 순으로, 가격 · 놓일 자리 · 그림 키 · 보유 여부와 함께 준다")
		void list() throws Exception {
			get("/shop/items").andExpect(status().isOk())
				.andExpect(jsonPath("$.items", hasSize(6)))
				.andExpect(jsonPath("$.items[*].code").value(contains("PLANT_MONSTERA", "RUG_CLOUD", "WALLPAPER_STRIPE",
						"FRAME_STAR", "CUSHION", "LAMP_STAND")))
				.andExpect(jsonPath("$.items[0].name").value("몬스테라 화분"))
				.andExpect(jsonPath("$.items[0].kind").value("PLANT"))
				.andExpect(jsonPath("$.items[0].price").value(20))
				.andExpect(jsonPath("$.items[0].slotType").value("FLOOR"))
				.andExpect(jsonPath("$.items[0].assetKey").value("plant_monstera"))
				.andExpect(jsonPath("$.items[0].owned").value(false));
		}

		@Test
		@DisplayName("판매를 멈춘 아이템은 보이지 않는다")
		void inactiveHidden() throws Exception {
			jdbc.update("update room_items set active = false where code = 'CUSHION'");
			try {
				get("/shop/items").andExpect(jsonPath("$.items", hasSize(5)));
			}
			finally {
				jdbc.update("update room_items set active = true where code = 'CUSHION'");
			}
		}

	}

	@Nested
	@DisplayName("POST /shop/purchases")
	class Purchase {

		@Test
		@DisplayName("잔액이 가격과 같으면 사고 잔액은 0. 원장에 구매 −가격, 상점 목록에 보유로 보인다")
		void exactBalance() throws Exception {
			give(10); // 시작 선물 10 + 10 = 20

			purchase("PLANT_MONSTERA", UUID.randomUUID()).andExpect(status().isCreated())
				.andExpect(jsonPath("$.itemCode").value("PLANT_MONSTERA"))
				.andExpect(jsonPath("$.price").value(20))
				.andExpect(jsonPath("$.balance").value(0));

			assertThat(balance()).isZero();
			assertThat(jdbc.queryForMap(
					"select amount, reason from reward_ledger where user_id = ? and reason = 'PURCHASE'", userId))
				.containsEntry("amount", -20);
			get("/shop/items").andExpect(jsonPath("$.items[0].owned").value(true));
		}

		@Test
		@DisplayName("같은 요청 ID · 같은 아이템으로 다시 보내면 200과 같은 결과, 두 번 빼지 않는다. 다른 아이템이면 409")
		void idempotent() throws Exception {
			give(30);
			var key = UUID.randomUUID();
			purchase("PLANT_MONSTERA", key).andExpect(status().isCreated());

			purchase("PLANT_MONSTERA", key).andExpect(status().isOk())
				.andExpect(jsonPath("$.price").value(20))
				.andExpect(jsonPath("$.balance").value(20));
			purchase("CUSHION", key).andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("IDEMPOTENCY_KEY_CONFLICT"));

			assertThat(balance()).isEqualTo(20);
		}

		@Test
		@DisplayName("잔액이 모자라면 409 INSUFFICIENT_BALANCE, 아무것도 바뀌지 않는다")
		void insufficient() throws Exception {
			give(9); // 19 < 20

			purchase("PLANT_MONSTERA", UUID.randomUUID()).andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("INSUFFICIENT_BALANCE"));

			assertThat(balance()).isEqualTo(19);
			assertThat(count("user_items")).isZero();
		}

		@Test
		@DisplayName("이미 가진 아이템을 새 요청으로 사면 409 ITEM_ALREADY_OWNED")
		void alreadyOwned() throws Exception {
			give(40);
			purchase("PLANT_MONSTERA", UUID.randomUUID()).andExpect(status().isCreated());

			purchase("PLANT_MONSTERA", UUID.randomUUID()).andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("ITEM_ALREADY_OWNED"));

			assertThat(balance()).isEqualTo(30);
		}

		@Test
		@DisplayName("없는 아이템 · 판매를 멈춘 아이템은 404 ITEM_NOT_AVAILABLE")
		void notAvailable() throws Exception {
			give(100);
			purchase("NO_SUCH_ITEM", UUID.randomUUID()).andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("ITEM_NOT_AVAILABLE"));

			jdbc.update("update room_items set active = false where code = 'CUSHION'");
			try {
				purchase("CUSHION", UUID.randomUUID()).andExpect(status().isNotFound())
					.andExpect(jsonPath("$.code").value("ITEM_NOT_AVAILABLE"));
			}
			finally {
				jdbc.update("update room_items set active = true where code = 'CUSHION'");
			}
		}

		@Test
		@DisplayName("코드가 긴(30자) 아이템도 살 수 있다 (PR #76 리뷰)")
		void longCode() throws Exception {
			var code = "DECOR_" + "X".repeat(24);
			jdbc.update("insert into room_items (code, kind, name, price, slot_type, asset_key, sort_order) "
					+ "values (?, 'DECOR', '테스트 소품', 5, 'WALL', 'test', 999)", code);
			try {
				purchase(code, UUID.randomUUID()).andExpect(status().isCreated());
			}
			finally {
				jdbc.update("delete from user_items where item_code = ?", code);
				jdbc.update("delete from room_items where code = ?", code);
			}
		}

		@Test
		@DisplayName("요청 ID가 없으면 400")
		void requestIdRequired() throws Exception {
			mockMvc.perform(authed(MockMvcRequestBuilders.post("/shop/purchases")).contentType(MediaType.APPLICATION_JSON)
				.content("{\"itemCode\": \"PLANT_MONSTERA\"}")).andExpect(status().isBadRequest());
		}

		@Test
		@DisplayName("한 개 값만 있는데 두 아이템을 동시에 사도 하나만 사지고 잔액은 음수가 되지 않는다")
		void concurrent() throws Exception {
			give(15); // 25: 몬스테라(20) · 별 액자(25) 중 하나만
			var tasks = new ArrayList<Callable<Integer>>();
			for (var code : new String[] { "PLANT_MONSTERA", "FRAME_STAR" }) {
				tasks.add(() -> purchase(code, UUID.randomUUID()).andReturn().getResponse().getStatus());
			}
			try (var pool = Executors.newFixedThreadPool(2)) {
				var statuses = new ArrayList<Integer>();
				for (var f : pool.invokeAll(tasks)) {
					statuses.add(f.get());
				}
				assertThat(statuses).containsExactlyInAnyOrder(201, 409);
			}

			assertThat(balance()).isGreaterThanOrEqualTo(0).isEqualTo(ledgerSum());
		}

		@Test
		@DisplayName("구매는 오늘 받은 별사탕 수를 줄이지 않는다")
		void notCountedAsEarned() throws Exception {
			give(10);
			purchase("PLANT_MONSTERA", UUID.randomUUID()).andExpect(status().isCreated());

			get("/wallet").andExpect(jsonPath("$.today.earned").value(10))
				.andExpect(jsonPath("$.recent[0].reason").value("PURCHASE"))
				.andExpect(jsonPath("$.recent[0].amount").value(-20));
		}

	}

	@Nested
	@DisplayName("방 배치")
	class Room {

		@BeforeEach
		void own() throws Exception {
			give(200);
			for (var code : new String[] { "PLANT_MONSTERA", "RUG_CLOUD", "FRAME_STAR" }) {
				purchase(code, UUID.randomUUID()).andExpect(status().isCreated());
			}
		}

		@Test
		@DisplayName("처음에는 빈 방과 가진 아이템 목록")
		void emptyRoom() throws Exception {
			get("/room").andExpect(status().isOk())
				.andExpect(jsonPath("$.placements", empty()))
				.andExpect(jsonPath("$.owned[*].code").value(contains("PLANT_MONSTERA", "RUG_CLOUD", "FRAME_STAR")));
		}

		@Test
		@DisplayName("가진 아이템을 맞는 슬롯에 놓고, 같은 슬롯에 다른 아이템을 놓으면 바꾼다")
		void place() throws Exception {
			put("FLOOR_LEFT", "PLANT_MONSTERA").andExpect(status().isOk())
				.andExpect(jsonPath("$.placements[0].slot").value("FLOOR_LEFT"))
				.andExpect(jsonPath("$.placements[0].itemCode").value("PLANT_MONSTERA"));
			put("RUG", "RUG_CLOUD").andExpect(status().isOk());

			get("/room").andExpect(jsonPath("$.placements", hasSize(2)));
		}

		@Test
		@DisplayName("다른 슬롯에 놓여 있던 같은 아이템은 옮긴다 (한 아이템은 한 자리에만)")
		void move() throws Exception {
			put("FLOOR_LEFT", "PLANT_MONSTERA").andExpect(status().isOk());

			put("FLOOR_RIGHT", "PLANT_MONSTERA").andExpect(status().isOk())
				.andExpect(jsonPath("$.placements", hasSize(1)))
				.andExpect(jsonPath("$.placements[0].slot").value("FLOOR_RIGHT"));
		}

		@Test
		@DisplayName("가지지 않은 아이템은 409 ITEM_NOT_OWNED")
		void notOwned() throws Exception {
			put("FLOOR_RIGHT", "LAMP_STAND").andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("ITEM_NOT_OWNED"));
		}

		@Test
		@DisplayName("맞지 않는 슬롯 · 없는 슬롯은 400")
		void wrongSlot() throws Exception {
			put("WALL_LEFT", "PLANT_MONSTERA").andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
			put("SHELF", "PLANT_MONSTERA").andExpect(status().isBadRequest());
		}

		@Test
		@DisplayName("슬롯을 비운다. 이미 비어 있어도 204")
		void clear() throws Exception {
			put("WALL_LEFT", "FRAME_STAR").andExpect(status().isOk());

			mockMvc.perform(authed(MockMvcRequestBuilders.delete("/room/placements/WALL_LEFT")))
				.andExpect(status().isNoContent());
			mockMvc.perform(authed(MockMvcRequestBuilders.delete("/room/placements/WALL_LEFT")))
				.andExpect(status().isNoContent());
			get("/room").andExpect(jsonPath("$.placements", empty()));
		}

		@Test
		@DisplayName("다른 사용자의 방에는 보이지 않는다")
		void isolated() throws Exception {
			put("FLOOR_LEFT", "PLANT_MONSTERA").andExpect(status().isOk());
			var other = new TestUsers(mockMvc).consented();

			mockMvc.perform(MockMvcRequestBuilders.get("/room").header(HttpHeaders.AUTHORIZATION, "Bearer " + other))
				.andExpect(jsonPath("$.placements", empty()))
				.andExpect(jsonPath("$.owned", empty()));
		}

		ResultActions put(String slot, String itemCode) throws Exception {
			return mockMvc.perform(authed(MockMvcRequestBuilders.put("/room/placements/" + slot))
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"itemCode\": \"" + itemCode + "\"}"));
		}

	}

	/** 테스트용 지급 (상한 안 지급 사유로 원장 · 지갑에 더한다) */
	void give(int amount) {
		jdbc.update("""
				insert into reward_ledger (user_id, amount, reason, idempotency_key, local_date, created_at)
				values (?, ?, 'MISSION_DAY', ?, ?, ?)""", userId, amount, "TEST:" + UUID.randomUUID(),
				Date.valueOf(LocalDate.of(2026, 12, 16)), Timestamp.from(NOW));
		jdbc.update("update user_wallets set balance = balance + ? where user_id = ?", amount, userId);
	}

	int balance() {
		return jdbc.queryForObject("select balance from user_wallets where user_id = ?", Integer.class, userId);
	}

	int ledgerSum() {
		return jdbc.queryForObject("select coalesce(sum(amount), 0) from reward_ledger where user_id = ?",
				Integer.class, userId);
	}

	int count(String table) {
		return jdbc.queryForObject("select count(*) from " + table + " where user_id = ?", Integer.class, userId);
	}

	ResultActions purchase(String code, UUID key) throws Exception {
		return mockMvc.perform(authed(MockMvcRequestBuilders.post("/shop/purchases")).contentType(MediaType.APPLICATION_JSON)
			.content("{\"itemCode\": \"%s\", \"clientRequestId\": \"%s\"}".formatted(code, key)));
	}

	ResultActions get(String path) throws Exception {
		return mockMvc.perform(authed(MockMvcRequestBuilders.get(path)));
	}

	MockHttpServletRequestBuilder authed(MockHttpServletRequestBuilder builder) {
		return builder.header(HttpHeaders.AUTHORIZATION, "Bearer " + access);
	}

}
