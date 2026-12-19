package com.glucomate.insight;

import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.glucomate.insight.domain.InsightSettings;
import com.glucomate.insight.domain.TimeSlot;
import com.glucomate.insight.store.InsightStore;

/**
 * 다른 모듈(mission)이 읽는 인사이트. 다른 모듈은 insight의 저장소를 직접 쓰지 않고 이 서비스만 쓴다.
 */
@Service
public class InsightReadService {

	private final InsightStore store;

	private final InsightSettings settings;

	InsightReadService(InsightStore store, InsightSettings settings) {
		this.store = store;
		this.settings = settings;
	}

	/** 활성 인사이트와 비교 그룹 (실험 제안의 근거) */
	@Transactional(readOnly = true)
	public List<ActiveInsight> active(long userId) {
		return store.findActive(userId)
			.stream()
			.map(i -> new ActiveInsight(i.id(), i.type(), i.subjectKey(), i.headline(),
					i.groups().stream().map(g -> new Group(g.key(), g.label(), g.value(), g.count())).toList()))
			.toList();
	}

	/** I-05 시간대: 그룹 키 · 이름 · 시작 시각(포함) · 끝 시각(제외, 마지막은 24) */
	public List<TimeSlotView> timeSlots() {
		var starts = settings.slotStartHours();
		var slots = TimeSlot.values();
		var views = new ArrayList<TimeSlotView>();
		for (int i = 0; i < slots.length; i++) {
			int to = i + 1 < starts.size() ? starts.get(i + 1) : 24;
			views.add(new TimeSlotView(slots[i].name(), slots[i].label(), starts.get(i), to));
		}
		return List.copyOf(views);
	}

	/**
	 * @param type I-01 ~ I-07
	 * @param groups value는 유형마다 평균 상승폭 · 공복 평균(mg/dL) · 범위 밖 비율(%)
	 */
	public record ActiveInsight(long id, String type, String subjectKey, String headline, List<Group> groups) {
	}

	public record Group(String key, String label, int value, int count) {
	}

	public record TimeSlotView(String key, String label, int fromHour, int toHour) {
	}

}
