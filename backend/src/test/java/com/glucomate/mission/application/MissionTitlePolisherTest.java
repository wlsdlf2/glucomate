package com.glucomate.mission.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.glucomate.mission.domain.MissionTarget;
import com.glucomate.mission.domain.MissionTemplate;
import com.glucomate.mission.domain.PolishedTitleRule;

class MissionTitlePolisherTest {

	static final MissionTarget MENU = new MissionTarget(MissionTemplate.M03, null, "MENU:7", "짜장면", null);

	static final String TEMPLATE = "짜장면 대신 다른 메뉴를 먹으면 내 혈당은 어떨까?";

	/** 제안 상태인 실험의 제목 (없으면 그 사이 수락 · 거절 · 만료) */
	final Map<Long, String> suggested = new HashMap<>();

	final MissionTitlePolisher.Store store = new MissionTitlePolisher.Store() {

		@Override
		public Optional<MissionTarget> suggestedTarget(long missionId) {
			return suggested.containsKey(missionId) ? Optional.of(MENU) : Optional.empty();
		}

		@Override
		public boolean retitle(long missionId, String expected, String title) {
			if (!expected.equals(suggested.get(missionId))) {
				return false;
			}
			suggested.put(missionId, title);
			return true;
		}

	};

	MissionTitlePolisher polisher(TextModel model) {
		var titles = new MissionTitles(MissionTitlesTest.COPY, new PolishedTitleRule(60), Optional.of(model), true,
				Duration.ofMillis(300));
		return new MissionTitlePolisher(titles, store);
	}

	@Test
	@DisplayName("저장된 제안이 아직 템플릿 제목이면 다듬은 제목으로 바꾼다 (AI는 잠금 · 트랜잭션 밖에서)")
	void retitled() {
		suggested.put(1L, TEMPLATE);

		polisher((system, user) -> "{대상} 말고 다른 메뉴를 먹어 보면 어떨까?").polish(List.of(1L));

		assertThat(suggested).containsEntry(1L, "짜장면 말고 다른 메뉴를 먹어 보면 어떨까?");
	}

	@Test
	@DisplayName("그 사이 수락 · 거절해 제안이 아니면 AI를 부르지 않고 그대로 둔다")
	void notSuggestedAnymore() {
		var called = new boolean[1];

		polisher((system, user) -> {
			called[0] = true;
			return "{대상} 말고 다른 메뉴를 먹어 보면 어떨까?";
		}).polish(List.of(2L));

		assertThat(called[0]).isFalse();
	}

	@Test
	@DisplayName("AI가 실패하면(템플릿 그대로) 저장하지 않는다")
	void failed() {
		suggested.put(3L, TEMPLATE);

		polisher((system, user) -> {
			throw new IllegalStateException("down");
		}).polish(List.of(3L));

		assertThat(suggested).containsEntry(3L, TEMPLATE);
	}

}
