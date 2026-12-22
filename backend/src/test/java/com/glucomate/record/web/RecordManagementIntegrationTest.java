package com.glucomate.record.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.glucomate.record.RecordDeleted;
import com.glucomate.record.RecordUpdated;
import com.glucomate.support.IntegrationTest;
import com.glucomate.support.TestUsers;
import com.jayway.jsonpath.JsonPath;

/**
 * 세 기록(혈당 · 식사 · 운동)에 똑같이 적용되는 조회 · 수정 · 삭제 규칙: 남의 기록 404, version 충돌 409,
 * soft delete, 이벤트, 동의 철회. 기록별 입력 검증은 각 기록의 수정 테스트에서.
 */
@IntegrationTest
@AutoConfigureMockMvc
@RecordApplicationEvents
@DisplayName("기록 조회 · 수정 · 삭제 공통 (혈당 · 식사 · 운동)")
class RecordManagementIntegrationTest {

	/** TestClock 기본 시각(2026-12-16T00:00Z = 서울 09:00)보다 30분 전 */
	static final String AT = "2026-12-16T08:30:00+09:00";

	/** AT이 들어가는 조회 기간 (서울 12월 16일 하루) */
	static final String FROM = "2026-12-16T00:00:00+09:00";

	static final String TO = "2026-12-17T00:00:00+09:00";

	/** 기록 종류별 요청 모양 */
	enum Kind {

		GLUCOSE("/glucose-records", "GLUCOSE", "glucose_records") {
			@Override
			String createBody(UUID key, String at) {
				return GlucoseRecordIntegrationTest.body(key, 120, at, "FASTING", null);
			}

			@Override
			String patchBody(long version, String at, int variant) {
				return "{\"version\": " + version + ", \"valueMgDl\": " + (130 + variant) + ", \"measuredAt\": \"" + at
						+ "\", \"context\": \"FASTING\"}";
			}

			@Override
			String sameAsCreated(long version, String at) {
				return "{\"version\": " + version + ", \"valueMgDl\": 120, \"measuredAt\": \"" + at
						+ "\", \"context\": \"FASTING\"}";
			}
		},

		MEAL("/meal-records", "MEAL", "meal_records") {
			@Override
			String createBody(UUID key, String at) {
				return MealRecordIntegrationTest.body(key, at, null, null, null);
			}

			@Override
			String patchBody(long version, String at, int variant) {
				return "{\"version\": " + version + ", \"mealType\": \"DINNER\", \"eatenAt\": \"" + at
						+ "\", \"carbsG\": " + (60 + variant) + "}";
			}

			@Override
			String sameAsCreated(long version, String at) {
				return "{\"version\": " + version + ", \"mealType\": \"DINNER\", \"eatenAt\": \"" + at + "\"}";
			}
		},

		EXERCISE("/exercise-records", "EXERCISE", "exercise_records") {
			@Override
			String createBody(UUID key, String at) {
				return ExerciseRecordIntegrationTest.body(key, "WALK", at, 30, "LIGHT");
			}

			@Override
			String patchBody(long version, String at, int variant) {
				return "{\"version\": " + version + ", \"kind\": \"WALK\", \"startedAt\": \"" + at
						+ "\", \"durationMin\": " + (45 + variant) + ", \"intensity\": \"LIGHT\"}";
			}

			@Override
			String sameAsCreated(long version, String at) {
				return "{\"version\": " + version + ", \"kind\": \"WALK\", \"startedAt\": \"" + at
						+ "\", \"durationMin\": 30, \"intensity\": \"LIGHT\"}";
			}
		};

		final String path;

		final String type;

		final String table;

		Kind(String path, String type, String table) {
			this.path = path;
			this.type = type;
			this.table = table;
		}

		abstract String createBody(UUID key, String at);

		/** 만든 기록과 다른 내용의 수정 요청. variant마다 내용이 다르다 */
		abstract String patchBody(long version, String at, int variant);

		/** 만든 기록과 같은 내용의 수정 요청 */
		abstract String sameAsCreated(long version, String at);

	}

	@Autowired
	MockMvc mockMvc;

	@Autowired
	JwtDecoder jwtDecoder;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	ApplicationEvents events;

	TestUsers users;

	@BeforeEach
	void setUpUsers() {
		users = new TestUsers(mockMvc);
	}

	@Nested
	@DisplayName("version")
	class Version {

		@ParameterizedTest(name = "{0}")
		@EnumSource(Kind.class)
		@DisplayName("만든 기록의 응답에 version 0이 있다")
		void createdVersion(Kind kind) throws Exception {
			create(users.consented(), kind, UUID.randomUUID(), AT).andExpect(jsonPath("$.version").value(0));
		}

		@ParameterizedTest(name = "{0}")
		@EnumSource(Kind.class)
		@DisplayName("수정하면 200이고 version이 1 늘며, 목록에도 수정한 값이 나온다")
		void updated(Kind kind) throws Exception {
			var access = users.consented();
			long id = createdId(access, kind);

			update(access, kind, id, kind.patchBody(0, AT, 1)).andExpect(status().isOk())
				.andExpect(jsonPath("$.id").value(id))
				.andExpect(jsonPath("$.version").value(1));

			list(access, kind).andExpect(status().isOk())
				.andExpect(jsonPath("$.items[0].id").value(id))
				.andExpect(jsonPath("$.items[0].version").value(1));
		}

		@ParameterizedTest(name = "{0}")
		@EnumSource(Kind.class)
		@DisplayName("다른 기기가 먼저 수정한 뒤 옛 version으로 수정하면 409 RECORD_VERSION_CONFLICT이고 먼저 수정한 값이 남는다")
		void staleVersion(Kind kind) throws Exception {
			var access = users.consented();
			long id = createdId(access, kind);
			update(access, kind, id, kind.patchBody(0, AT, 1)).andExpect(status().isOk());

			update(access, kind, id, kind.patchBody(0, AT, 2)).andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("RECORD_VERSION_CONFLICT"));

			assertThat(versionOf(kind, id)).isEqualTo(1);
		}

		@ParameterizedTest(name = "{0}")
		@EnumSource(Kind.class)
		@DisplayName("두 기기가 같은 version으로 동시에 수정하면(10번) 하나만 200이고 나머지는 409")
		void concurrentUpdates(Kind kind) throws Exception {
			var access = users.consented();
			long id = createdId(access, kind);
			var ready = new CountDownLatch(1);
			var responses = new ArrayList<Future<MockHttpServletResponse>>();

			try (var executor = Executors.newFixedThreadPool(10)) {
				for (int i = 0; i < 10; i++) {
					var json = kind.patchBody(0, AT, i + 1);
					responses.add(executor.submit(() -> {
						ready.await();
						return update(access, kind, id, json).andReturn().getResponse();
					}));
				}
				ready.countDown();
			}

			var statuses = new ArrayList<Integer>();
			for (var future : responses) {
				statuses.add(future.get().getStatus());
			}
			assertThat(statuses).containsOnly(200, 409).filteredOn(s -> s == 200).hasSize(1);
			assertThat(versionOf(kind, id)).isEqualTo(1);
			assertThat(events.stream(RecordUpdated.class)).hasSize(1);
		}

		@ParameterizedTest(name = "{0}")
		@EnumSource(Kind.class)
		@DisplayName("바뀐 것이 없는 수정은 200이고 version이 그대로이며 RecordUpdated를 발행하지 않는다")
		void unchanged(Kind kind) throws Exception {
			var access = users.consented();
			long id = createdId(access, kind);

			update(access, kind, id, kind.sameAsCreated(0, AT)).andExpect(status().isOk())
				.andExpect(jsonPath("$.version").value(0));

			assertThat(events.stream(RecordUpdated.class)).isEmpty();
		}

		@ParameterizedTest(name = "{0}")
		@EnumSource(Kind.class)
		@DisplayName("version 없이 수정하면 400 VALIDATION_FAILED이고 errors 항목은 version")
		void missingVersion(Kind kind) throws Exception {
			var access = users.consented();
			long id = createdId(access, kind);
			var json = kind.patchBody(0, AT, 1).replace("\"version\": 0, ", "");

			update(access, kind, id, json).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
				.andExpect(jsonPath("$.errors[0].field").value("version"));
		}

	}

	@Nested
	@DisplayName("남의 기록 · 없는 기록")
	class Ownership {

		@ParameterizedTest(name = "{0}")
		@EnumSource(Kind.class)
		@DisplayName("남의 기록을 수정하면 404 NOT_FOUND이고 바뀌지 않는다")
		void updateOthers(Kind kind) throws Exception {
			var owner = users.consented();
			long id = createdId(owner, kind);

			update(users.consented(), kind, id, kind.patchBody(0, AT, 1)).andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("NOT_FOUND"));

			assertThat(versionOf(kind, id)).isZero();
			// 같은 요청을 주인이 보내면 수정된다 (404가 경로가 없어서 난 것이 아님)
			update(owner, kind, id, kind.patchBody(0, AT, 1)).andExpect(status().isOk());
		}

		@ParameterizedTest(name = "{0}")
		@EnumSource(Kind.class)
		@DisplayName("남의 기록을 삭제하면 404 NOT_FOUND이고 지워지지 않는다")
		void deleteOthers(Kind kind) throws Exception {
			var owner = users.consented();
			long id = createdId(owner, kind);

			remove(users.consented(), kind, id).andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("NOT_FOUND"));

			assertThat(isDeleted(kind, id)).isFalse();
			remove(owner, kind, id).andExpect(status().isNoContent());
		}

		@ParameterizedTest(name = "{0}")
		@EnumSource(Kind.class)
		@DisplayName("남의 기록은 목록에 나오지 않는다")
		void listOthers(Kind kind) throws Exception {
			createdId(users.consented(), kind);

			list(users.consented(), kind).andExpect(status().isOk())
				.andExpect(jsonPath("$.items").isEmpty())
				.andExpect(jsonPath("$.nextCursor").value(nullValue()));
		}

		@ParameterizedTest(name = "{0}")
		@EnumSource(Kind.class)
		@DisplayName("없는 기록을 수정 · 삭제하면 404 NOT_FOUND")
		void missing(Kind kind) throws Exception {
			var access = users.consented();
			long id = createdId(access, kind);

			update(access, kind, Long.MAX_VALUE, kind.patchBody(0, AT, 1)).andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("NOT_FOUND"));
			remove(access, kind, Long.MAX_VALUE).andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("NOT_FOUND"));
			// 있는 기록에는 같은 요청이 통한다
			update(access, kind, id, kind.patchBody(0, AT, 1)).andExpect(status().isOk());
		}

	}

	@Nested
	@DisplayName("삭제")
	class Delete {

		@ParameterizedTest(name = "{0}")
		@EnumSource(Kind.class)
		@DisplayName("삭제하면 204이고 목록에서 빠지지만, 행은 deleted_at을 채운 채 남는다 (soft delete)")
		void softDeleted(Kind kind) throws Exception {
			var access = users.consented();
			long id = createdId(access, kind);

			remove(access, kind, id).andExpect(status().isNoContent());

			list(access, kind).andExpect(jsonPath("$.items").isEmpty());
			assertThat(isDeleted(kind, id)).isTrue();
		}

		@ParameterizedTest(name = "{0}")
		@EnumSource(Kind.class)
		@DisplayName("삭제한 기록을 다시 삭제 · 수정하면 404 NOT_FOUND")
		void afterDelete(Kind kind) throws Exception {
			var access = users.consented();
			long id = createdId(access, kind);
			remove(access, kind, id).andExpect(status().isNoContent());

			remove(access, kind, id).andExpect(status().isNotFound());
			update(access, kind, id, kind.patchBody(0, AT, 1)).andExpect(status().isNotFound());
		}

		@ParameterizedTest(name = "{0}")
		@EnumSource(Kind.class)
		@DisplayName("삭제한 기록의 clientRequestId로 다시 만들면 404 NOT_FOUND이고 되살리거나 새로 저장하지 않는다")
		void recreateWithDeletedKey(Kind kind) throws Exception {
			var access = users.consented();
			var key = UUID.randomUUID();
			long id = idOf(create(access, kind, key, AT).andExpect(status().isCreated()));
			remove(access, kind, id).andExpect(status().isNoContent());

			create(access, kind, key, AT).andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("NOT_FOUND"));

			assertThat(isDeleted(kind, id)).isTrue();
			assertThat(countByKey(kind, key)).isEqualTo(1);
		}

	}

	@Nested
	@DisplayName("이벤트")
	class Event {

		@ParameterizedTest(name = "{0}")
		@EnumSource(Kind.class)
		@DisplayName("수정하면 RecordUpdated(기록 종류, ID, 사용자)를 한 번 발행한다")
		void updated(Kind kind) throws Exception {
			var access = users.consented();
			long id = createdId(access, kind);

			update(access, kind, id, kind.patchBody(0, AT, 1)).andExpect(status().isOk());

			assertThat(events.stream(RecordUpdated.class)).singleElement()
				.isEqualTo(new RecordUpdated(kind.type, id, userIdOf(access)));
		}

		@ParameterizedTest(name = "{0}")
		@EnumSource(Kind.class)
		@DisplayName("삭제하면 RecordDeleted(기록 종류, ID, 사용자)를 한 번 발행한다")
		void deleted(Kind kind) throws Exception {
			var access = users.consented();
			long id = createdId(access, kind);

			remove(access, kind, id).andExpect(status().isNoContent());

			assertThat(events.stream(RecordDeleted.class)).singleElement()
				.isEqualTo(new RecordDeleted(kind.type, id, userIdOf(access)));
		}

		@ParameterizedTest(name = "{0}")
		@EnumSource(Kind.class)
		@DisplayName("수정 · 삭제에 실패하면(409 · 404) 이벤트를 발행하지 않는다")
		void notPublishedOnFailure(Kind kind) throws Exception {
			var access = users.consented();
			long id = createdId(access, kind);

			update(access, kind, id, kind.patchBody(5, AT, 1)).andExpect(status().isConflict());
			remove(users.consented(), kind, id).andExpect(status().isNotFound());

			assertThat(events.stream(RecordUpdated.class)).isEmpty();
			assertThat(events.stream(RecordDeleted.class)).isEmpty();
		}

		@Test
		@DisplayName("RecordUpdated · RecordDeleted에는 수치 · 메뉴 · 메모가 없다")
		void noHealthValues() {
			assertThat(Arrays.stream(RecordUpdated.class.getRecordComponents()).map(c -> c.getName()))
				.containsExactly("recordType", "recordId", "userId");
			assertThat(Arrays.stream(RecordDeleted.class.getRecordComponents()).map(c -> c.getName()))
				.containsExactly("recordType", "recordId", "userId");
		}

	}

	@Nested
	@DisplayName("민감정보 동의 철회 후")
	class ConsentRevoked {

		@ParameterizedTest(name = "{0}")
		@EnumSource(Kind.class)
		@DisplayName("수정은 403 HEALTH_CONSENT_REVOKED이고 바뀌지 않는다")
		void updateForbidden(Kind kind) throws Exception {
			var access = users.consented();
			long id = createdId(access, kind);
			revokeHealthConsent(access);

			update(access, kind, id, kind.patchBody(0, AT, 1)).andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("HEALTH_CONSENT_REVOKED"));

			assertThat(versionOf(kind, id)).isZero();
		}

		@ParameterizedTest(name = "{0}")
		@EnumSource(Kind.class)
		@DisplayName("남의 기록 · 없는 기록을 수정하면 403이 아니라 404 NOT_FOUND (남의 리소스는 항상 404)")
		void othersStillNotFound(Kind kind) throws Exception {
			long othersId = createdId(users.consented(), kind);
			var access = users.consented();
			revokeHealthConsent(access);

			update(access, kind, othersId, kind.patchBody(0, AT, 1)).andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("NOT_FOUND"));
			update(access, kind, Long.MAX_VALUE, kind.patchBody(0, AT, 1)).andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("NOT_FOUND"));
		}

		@ParameterizedTest(name = "{0}")
		@EnumSource(Kind.class)
		@DisplayName("조회와 삭제는 할 수 있다 (열람 · 삭제는 정보주체 권리)")
		void listAndDeleteAllowed(Kind kind) throws Exception {
			var access = users.consented();
			long id = createdId(access, kind);
			revokeHealthConsent(access);

			list(access, kind).andExpect(status().isOk()).andExpect(jsonPath("$.items[0].id").value(id));
			remove(access, kind, id).andExpect(status().isNoContent());
		}

	}

	@ParameterizedTest(name = "{0}")
	@EnumSource(Kind.class)
	@DisplayName("목록은 기록 종류의 시각(측정 · 식사 · 운동 시작)으로 기간을 거른다")
	void listByRecordTime(Kind kind) throws Exception {
		var access = users.consented();
		long inside = createdId(access, kind);
		create(access, kind, UUID.randomUUID(), "2026-12-15T23:59:59+09:00").andExpect(status().isCreated());

		list(access, kind).andExpect(status().isOk())
			.andExpect(jsonPath("$.items.length()").value(1))
			.andExpect(jsonPath("$.items[0].id").value(inside));
	}

	ResultActions create(String access, Kind kind, UUID key, String at) throws Exception {
		return mockMvc.perform(post(kind.path).header(HttpHeaders.AUTHORIZATION, "Bearer " + access)
			.contentType(MediaType.APPLICATION_JSON)
			.content(kind.createBody(key, at)));
	}

	long createdId(String access, Kind kind) throws Exception {
		return idOf(create(access, kind, UUID.randomUUID(), AT).andExpect(status().isCreated()));
	}

	ResultActions update(String access, Kind kind, long id, String json) throws Exception {
		return mockMvc.perform(patch(kind.path + "/" + id).header(HttpHeaders.AUTHORIZATION, "Bearer " + access)
			.contentType(MediaType.APPLICATION_JSON)
			.content(json));
	}

	ResultActions remove(String access, Kind kind, long id) throws Exception {
		return mockMvc.perform(delete(kind.path + "/" + id).header(HttpHeaders.AUTHORIZATION, "Bearer " + access));
	}

	ResultActions list(String access, Kind kind) throws Exception {
		return mockMvc.perform(get(kind.path).header(HttpHeaders.AUTHORIZATION, "Bearer " + access)
			.param("from", FROM)
			.param("to", TO));
	}

	void revokeHealthConsent(String access) throws Exception {
		mockMvc.perform(post("/users/me/consents").header(HttpHeaders.AUTHORIZATION, "Bearer " + access)
			.contentType(MediaType.APPLICATION_JSON)
			.content("{\"consents\": [{\"type\": \"SENSITIVE_HEALTH\", \"version\": \"2026-12-01\", \"agreed\": false}]}"))
			.andExpect(status().isOk());
	}

	static long idOf(ResultActions result) throws Exception {
		var response = result.andReturn().getResponse().getContentAsString();
		return ((Number) JsonPath.read(response, "$.id")).longValue();
	}

	long versionOf(Kind kind, long id) {
		return jdbc.queryForObject("select version from " + kind.table + " where id = ?", Long.class, id);
	}

	boolean isDeleted(Kind kind, long id) {
		return jdbc.queryForObject("select deleted_at is not null from " + kind.table + " where id = ?",
				Boolean.class, id);
	}

	int countByKey(Kind kind, UUID key) {
		return jdbc.queryForObject("select count(*) from " + kind.table + " where client_request_id = ?",
				Integer.class, key);
	}

	long userIdOf(String access) {
		return Long.parseLong(jwtDecoder.decode(access).getSubject());
	}

}
