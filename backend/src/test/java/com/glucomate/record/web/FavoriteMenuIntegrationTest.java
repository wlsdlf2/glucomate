package com.glucomate.record.web;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.glucomate.support.IntegrationTest;
import com.glucomate.support.TestUsers;
import com.jayway.jsonpath.JsonPath;

/**
 * 즐겨찾기 메뉴: 식사 메뉴를 정규화한 이름으로 자동으로 묶고, 지워지지 않은 식사에서 많이 먹은 순으로 돌려준다.
 */
@IntegrationTest
@AutoConfigureMockMvc
@DisplayName("즐겨찾기 메뉴")
class FavoriteMenuIntegrationTest {

	@Autowired
	MockMvc mockMvc;

	TestUsers users;

	String access;

	@BeforeEach
	void setUp() throws Exception {
		users = new TestUsers(mockMvc);
		access = users.consented();
	}

	@Test
	@DisplayName("띄어쓰기만 다른 메뉴는 하나로 묶이고, 이름은 가장 최근에 적은 대로 보인다")
	void grouped() throws Exception {
		meal("2026-12-15T12:00:00+09:00", "제육 덮밥");
		meal("2026-12-15T19:00:00+09:00", "제육덮밥");

		favorites().andExpect(status().isOk())
			.andExpect(jsonPath("$.items", hasSize(1)))
			.andExpect(jsonPath("$.items[0].name").value("제육덮밥"))
			.andExpect(jsonPath("$.items[0].count").value(2))
			.andExpect(jsonPath("$.items[0].lastEatenAt").value("2026-12-15T10:00:00Z"));
	}

	@Test
	@DisplayName("많이 먹은 순, 횟수가 같으면 최근에 먹은 순이고 메뉴 없는 식사는 빠진다")
	void ordered() throws Exception {
		meal("2026-12-13T12:00:00+09:00", "김밥");
		meal("2026-12-14T12:00:00+09:00", "비빔밥");
		meal("2026-12-14T19:00:00+09:00", "비빔밥");
		meal("2026-12-15T12:00:00+09:00", "라면");
		meal("2026-12-15T19:00:00+09:00", null);

		favorites().andExpect(jsonPath("$.items[*].name", contains("비빔밥", "라면", "김밥")));
	}

	@Test
	@DisplayName("식사를 지우면 횟수가 줄고, 남은 식사가 없으면 목록에서 빠진다")
	void deleted() throws Exception {
		long first = meal("2026-12-14T12:00:00+09:00", "비빔밥");
		long second = meal("2026-12-15T12:00:00+09:00", "비빔밥");
		long only = meal("2026-12-15T19:00:00+09:00", "김밥");

		remove(first).andExpect(status().isNoContent());
		remove(only).andExpect(status().isNoContent());

		favorites().andExpect(jsonPath("$.items", hasSize(1)))
			.andExpect(jsonPath("$.items[0].name").value("비빔밥"))
			.andExpect(jsonPath("$.items[0].count").value(1));
		remove(second).andExpect(status().isNoContent());
		favorites().andExpect(jsonPath("$.items", hasSize(0)));
	}

	@Test
	@DisplayName("메뉴를 고치면 다른 즐겨찾기로 옮겨지고(이름은 방금 적은 대로), 메뉴를 비우면 묶음에서 빠진다")
	void updated() throws Exception {
		long id = meal("2026-12-15T12:00:00+09:00", "비빔밥");
		meal("2026-12-15T19:00:00+09:00", "김밥");

		update(id, 0, "김 밥").andExpect(status().isOk());
		favorites().andExpect(jsonPath("$.items", hasSize(1)))
			.andExpect(jsonPath("$.items[0].name").value("김 밥"))
			.andExpect(jsonPath("$.items[0].count").value(2));

		update(id, 1, null).andExpect(status().isOk());
		favorites().andExpect(jsonPath("$.items[0].count").value(1));
	}

	@Test
	@DisplayName("다른 사용자의 메뉴는 보이지 않는다")
	void otherUser() throws Exception {
		meal("2026-12-15T12:00:00+09:00", "비빔밥");
		access = users.consented();

		favorites().andExpect(jsonPath("$.items", hasSize(0)));
	}

	@Test
	@DisplayName("최대 20개까지 돌려준다")
	void limited() throws Exception {
		for (int i = 0; i < 21; i++) {
			meal("2026-12-15T%02d:00:00+09:00".formatted(i), "메뉴" + i);
		}

		favorites().andExpect(jsonPath("$.items", hasSize(20)));
	}

	ResultActions favorites() throws Exception {
		return mockMvc.perform(get("/favorite-menus").header(HttpHeaders.AUTHORIZATION, "Bearer " + access));
	}

	long meal(String eatenAt, String menu) throws Exception {
		var json = "{\"clientRequestId\": \"" + UUID.randomUUID() + "\", \"mealType\": \"LUNCH\", \"eatenAt\": \""
				+ eatenAt + "\", \"source\": \"APP\"" + (menu == null ? "" : ", \"menuText\": \"" + menu + "\"") + "}";
		var response = mockMvc
			.perform(post("/meal-records").header(HttpHeaders.AUTHORIZATION, "Bearer " + access)
				.contentType(MediaType.APPLICATION_JSON)
				.content(json))
			.andExpect(status().isCreated())
			.andReturn()
			.getResponse()
			.getContentAsString();
		return ((Number) JsonPath.read(response, "$.id")).longValue();
	}

	ResultActions update(long id, long version, String menu) throws Exception {
		var json = "{\"version\": " + version + ", \"mealType\": \"LUNCH\", \"eatenAt\": \"2026-12-15T12:00:00+09:00\""
				+ (menu == null ? "" : ", \"menuText\": \"" + menu + "\"") + "}";
		return mockMvc.perform(patch("/meal-records/" + id).header(HttpHeaders.AUTHORIZATION, "Bearer " + access)
			.contentType(MediaType.APPLICATION_JSON)
			.content(json));
	}

	ResultActions remove(long id) throws Exception {
		return mockMvc.perform(delete("/meal-records/" + id).header(HttpHeaders.AUTHORIZATION, "Bearer " + access));
	}
}
