package com.glucomate.mission;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

import org.awaitility.Awaitility;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import com.glucomate.mission.store.UserMissionRepository;
import com.glucomate.support.IntegrationTest;
import com.glucomate.support.TestClock;
import com.glucomate.support.TestUsers;
import com.jayway.jsonpath.JsonPath;

@IntegrationTest
@AutoConfigureMockMvc
@TestPropertySource(properties = "glucomate.ai.enabled=true")
@Import(MissionTitlePolishIntegrationTest.FakeChat.class)
@DisplayName("실험 제목 AI 다듬기 (DB)")
class MissionTitlePolishIntegrationTest {

	/** 서울 2026-12-16(수) 22:00 */
	static final Instant NOW = Instant.parse("2026-12-16T13:00:00Z");

	static final String FASTING_TEMPLATE = "일어나서 공복 혈당을 재 보면 어떨까?";

	static final String POLISHED = "아침에 눈뜨면 공복 혈당부터 재 볼까?";

	/** AI에 보낸 문장 */
	static final List<String> SENT = new CopyOnWriteArrayList<>();

	@TestConfiguration
	static class FakeChat {

		@Bean
		ChatModel fakeChatModel() {
			return prompt -> {
				SENT.add(prompt.getUserMessage().getText());
				return new ChatResponse(List.of(new Generation(new AssistantMessage(POLISHED))));
			};
		}

	}

	@Autowired
	MockMvc mockMvc;

	@Autowired
	TestClock clock;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	UserMissionRepository missions;

	String access;

	long userId;

	@BeforeEach
	void setUp() throws Exception {
		clock.setInstant(NOW);
		access = new TestUsers(mockMvc).consented("fake-" + UUID.randomUUID());
		var me = mockMvc.perform(MockMvcRequestBuilders.get("/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + access))
			.andReturn()
			.getResponse()
			.getContentAsString();
		userId = ((Number) JsonPath.read(me, "$.id")).longValue();
	}

	@Test
	@DisplayName("제안은 템플릿 제목으로 저장되고, 커밋 뒤 AI가 다듬은 제목으로 바뀐다 (조건에 맞지 않으면 템플릿 그대로)")
	void polishedAfterCommit() throws Exception {
		mockMvc.perform(MockMvcRequestBuilders.get("/missions?status=SUGGESTED")
			.header(HttpHeaders.AUTHORIZATION, "Bearer " + access));

		Awaitility.await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> assertThat(titleOf("M-06")).isEqualTo(POLISHED));
		// 식후 2시간 재기는 숫자 2가 빠진 답이라 템플릿 그대로
		assertThat(titleOf("M-04")).contains("2시간");
		// 보낸 문장은 제목 틀뿐 (사용자 정보 · 수치 없음)
		assertThat(SENT).isNotEmpty().allSatisfy(text -> assertThat(text).isIn(FASTING_TEMPLATE, titleOf("M-04")));
	}

	@Test
	@DisplayName("조건부 제목 바꾸기: 제안 · 템플릿 제목이면 1건, 수락했거나 제목이 다르면 0건")
	void retitle() {
		long suggested = insert("SUGGESTED", FASTING_TEMPLATE);
		long accepted = insert("IN_PROGRESS", FASTING_TEMPLATE);
		long changed = insert("SUGGESTED", "다른 제목");

		assertThat(retitle(suggested)).isEqualTo(1);
		assertThat(retitle(accepted)).isZero();
		assertThat(retitle(changed)).isZero();
		assertThat(jdbc.queryForObject("select title from user_missions where id = ?", String.class, suggested))
			.isEqualTo(POLISHED);
	}

	int retitle(long id) {
		return new org.springframework.transaction.support.TransactionTemplate(transactions)
			.execute(status -> missions.retitle(id, FASTING_TEMPLATE, POLISHED, NOW));
	}

	@Autowired
	org.springframework.transaction.PlatformTransactionManager transactions;

	String titleOf(String templateCode) {
		return jdbc.queryForObject(
				"select title from user_missions where user_id = ? and template_code = ? and status = 'SUGGESTED'",
				String.class, userId, templateCode);
	}

	long insert(String status, String title) {
		return jdbc.queryForObject("""
				insert into user_missions (user_id, template_code, title, reason, status, target_count, success_count,
				  suggested_on, created_at, updated_at)
				values (?, 'M-06', ?, '이유', ?, 3, 0, ?, ?, ?)
				returning id""", Long.class, userId, title, status, java.sql.Date.valueOf("2026-12-16"),
				Timestamp.from(NOW), Timestamp.from(NOW));
	}

}
