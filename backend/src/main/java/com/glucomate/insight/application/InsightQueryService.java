package com.glucomate.insight.application;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.glucomate.common.error.CommonErrorCode;
import com.glucomate.common.error.GlucomateException;
import com.glucomate.insight.config.InsightProperties;
import com.glucomate.insight.domain.InsightGroup;
import com.glucomate.insight.domain.InsightType;
import com.glucomate.insight.store.InsightStore;
import com.glucomate.insight.store.InsightStore.StoredInsight;

/** 인사이트 목록 · 상세 · 진행도 (19번) */
@Service
public class InsightQueryService {

	/** 유형별 제목 (디자인 인사이트 목록) */
	private static final Map<InsightType, String> TITLES = Map.of(InsightType.I01, "탄수화물 구간별 반응",
			InsightType.I02, "끼니별 반응", InsightType.I03, "식후 운동", InsightType.I04, "자주 먹는 메뉴 반응",
			InsightType.I05, "목표 범위 밖 시간대", InsightType.I06, "공복 추이", InsightType.I07, "전날 저녁과 다음 날 공복");

	private final InsightStore store;

	private final InsightCalculation calculation;

	private final InsightProperties properties;

	private final Clock clock;

	InsightQueryService(InsightStore store, InsightCalculation calculation, InsightProperties properties,
			Clock clock) {
		this.store = store;
		this.calculation = calculation;
		this.properties = properties;
		this.clock = clock;
	}

	/** 활성 인사이트, 처음 생긴 순서의 역순 */
	@Transactional(readOnly = true)
	public List<InsightSummary> list(long userId) {
		var now = clock.instant();
		return store.findActive(userId)
			.stream()
			.sorted(Comparator.comparing(StoredInsight::activatedAt).reversed().thenComparing(StoredInsight::type))
			.map(stored -> summaryOf(stored, now))
			.toList();
	}

	/** 활성 인사이트 하나. 남의 것 · 비활성 · 없는 ID는 404 */
	@Transactional(readOnly = true)
	public InsightDetail detail(long userId, long id) {
		var stored = store.findActive(userId, id);
		if (stored == null) {
			throw new GlucomateException(CommonErrorCode.NOT_FOUND);
		}
		return new InsightDetail(summaryOf(stored, clock.instant()), stored.groups());
	}

	/** 지금 기록 기준, 아직 없는 유형이 열리기까지 남은 기록 수 */
	@Transactional(readOnly = true)
	public List<ProgressView> progress(long userId) {
		return calculation.outcomeFor(userId, clock.instant())
			.progress()
			.stream()
			.map(p -> new ProgressView(p.type().code(), TITLES.get(p.type()), p.remaining(), p.menuName(),
					p.menuCount()))
			.toList();
	}

	private InsightSummary summaryOf(StoredInsight stored, Instant now) {
		var type = InsightType.ofCode(stored.type());
		boolean isNew = !now.isAfter(stored.activatedAt().plus(Duration.ofDays(properties.newBadgeDays())));
		return new InsightSummary(stored.id(), stored.type(), stored.subjectKey(), TITLES.get(type), stored.headline(),
				stored.sampleSize(), unitOf(type), stored.periodStart(), stored.periodEnd(), isNew);
	}

	/** 표본 수의 단위: 식사(짝) · 측정 · 공복(일) */
	private static String unitOf(InsightType type) {
		return switch (type) {
			case I01, I02, I03, I04 -> "MEAL";
			case I05 -> "READING";
			case I06, I07 -> "FASTING";
		};
	}

	public record InsightSummary(long id, String type, String subjectKey, String title, String headline,
			int sampleSize, String sampleUnit, LocalDate periodStart, LocalDate periodEnd, boolean isNew) {
	}

	public record InsightDetail(InsightSummary summary, List<InsightGroup> groups) {
	}

	public record ProgressView(String type, String title, int remaining, String menuName, int menuCount) {
	}

}
