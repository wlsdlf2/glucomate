package com.glucomate.notification.application;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.glucomate.notification.domain.AlarmFacts;
import com.glucomate.notification.domain.AlarmSettings;
import com.glucomate.notification.domain.AlarmType;
import com.glucomate.notification.domain.FrequencyLevel;
import com.glucomate.notification.domain.FrequencyRules;
import com.glucomate.notification.store.NotificationFrequency;
import com.glucomate.notification.store.NotificationFrequencyRepository;
import com.glucomate.notification.store.NotificationLog;
import com.glucomate.notification.store.NotificationLogRepository;
import com.glucomate.record.RecordReadService;

/** 자동 빈도 조절: 연속 무응답이면 줄이고, 응답하면 한 단계 복구, 사용자가 되돌리기 (docs/phase4-issues.md 42번) */
@Service
@Transactional
public class FrequencyService {

	/** 빈도를 조절하는 알림 (유형, 끼니) */
	private static final List<String[]> KEYS = List.of(new String[] { "FASTING", null },
			new String[] { "POST_MEAL", null }, new String[] { "MISSION", null },
			new String[] { "MEAL_CHECK", "BREAKFAST" }, new String[] { "MEAL_CHECK", "LUNCH" },
			new String[] { "MEAL_CHECK", "DINNER" });

	private final NotificationFrequencyRepository frequencies;

	private final NotificationLogRepository logs;

	private final RecordReadService records;

	private final Clock clock;

	private final FrequencyRules rules;

	/** 한 번에 읽는 최근 알림 수: 연속 무응답 + 아직 24시간이 안 지난 알림(이틀 치 하루 상한) */
	private final Limit recentLimit;

	FrequencyService(NotificationFrequencyRepository frequencies, NotificationLogRepository logs,
			RecordReadService records, Clock clock, FrequencyRules rules, AlarmSettings settings) {
		this.frequencies = frequencies;
		this.logs = logs;
		this.records = records;
		this.clock = clock;
		this.rules = rules;
		this.recentLimit = Limit.of(rules.ignoreStreak() + 2 * settings.dailyCap());
	}

	public record Reduced(String key, AlarmType type, String mealType, FrequencyLevel level) {
	}

	/** 지난번 조절 뒤로 연속 무응답이 쌓인 알림은 한 단계 줄이고, 응답한 알림은 한 단계 복구한 뒤, 빈도를 돌려준다 */
	public Map<String, AlarmFacts.Frequency> adjust(long userId, ZoneId zone) {
		var now = clock.instant();
		var saved = new HashMap<String, NotificationFrequency>();
		frequencies.findByUserIdOrderByAlarmKey(userId).forEach(f -> saved.put(f.getAlarmKey(), f));
		for (var pair : KEYS) {
			var key = FrequencyLevel.keyOf(AlarmType.valueOf(pair[0]), pair[1]);
			var current = saved.get(key);
			var level = current == null ? FrequencyLevel.FULL : current.getLevel();
			var since = current == null ? Instant.EPOCH : current.getAdjustedAt();
			var recent = pair[1] == null ? logs.findRecentSent(userId, pair[0], since, recentLimit)
					: logs.findRecentSentForMeal(userId, pair[0], pair[1], since, recentLimit);
			var next = nextLevel(userId, zone, level, recent, now);
			if (next != level) {
				if (current == null) {
					saved.put(key, frequencies.save(NotificationFrequency.of(userId, key, next, now)));
				}
				else {
					current.change(next, now);
				}
			}
		}
		var result = new HashMap<String, AlarmFacts.Frequency>();
		saved.forEach((key, f) -> result.put(key,
				new AlarmFacts.Frequency(f.getLevel(), f.getAdjustedAt().atZone(zone).toLocalDate())));
		return result;
	}

	private FrequencyLevel nextLevel(long userId, ZoneId zone, FrequencyLevel level, List<NotificationLog> recent,
			Instant now) {
		var tapped = recent.stream()
			.map(l -> new FrequencyRules.Sent(l.getSentAt(), l.getResponse() != null))
			.toList();
		// 누른 것만으로 평소 빈도 그대로면 기록을 읽지 않는다 (대부분의 회차)
		if (recent.isEmpty() || level == FrequencyLevel.FULL && rules.next(level, tapped, now) == level) {
			return level;
		}
		var from = recent.getLast().getSentAt().atZone(zone).toLocalDate().minusDays(1).atStartOfDay(zone).toInstant();
		var input = records.missionInput(userId, from, now.plusSeconds(1));
		var answered = recent.stream()
			.map(l -> new FrequencyRules.Sent(l.getSentAt(), l.getResponse() != null || recorded(l, input, zone)))
			.toList();
		return rules.next(level, answered, now);
	}

	/** 알림을 누르지 않았어도 알림이 가리킨 기록을 그날 남겼는지 (공복 값 · 그 식사의 식후 값 · 그 끼니 식사) */
	private static boolean recorded(NotificationLog log, RecordReadService.MissionInput input, ZoneId zone) {
		var day = log.getSentAt().atZone(zone).toLocalDate();
		return switch (AlarmType.valueOf(log.getType())) {
			case FASTING -> input.fastingDays().stream().anyMatch(f -> f.date().equals(day));
			case POST_MEAL -> log.getMealRecordId() != null
					&& input.pairs().stream().anyMatch(p -> p.mealId() == log.getMealRecordId());
			case MEAL_CHECK, MISSION -> input.meals()
				.stream()
				.anyMatch(m -> m.mealType().equals(log.getMealType())
						&& m.eatenAt().atZone(zone).toLocalDate().equals(day));
			default -> false;
		};
	}

	/** 알림에 처음 응답하면 그 알림 빈도를 한 단계 복구한다 */
	public void answered(long userId, NotificationLog log) {
		var key = FrequencyLevel.keyOf(AlarmType.valueOf(log.getType()), log.getMealType());
		if (key != null) {
			frequencies.findById(new NotificationFrequency.Key(userId, key))
				.ifPresent(f -> f.change(f.getLevel().afterAnswered(), clock.instant()));
		}
	}

	@Transactional(readOnly = true)
	public List<Reduced> reduced(long userId) {
		return frequencies.findByUserIdOrderByAlarmKey(userId)
			.stream()
			.filter(f -> f.getLevel() != FrequencyLevel.FULL)
			.map(f -> {
			var parts = f.getAlarmKey().split(":");
			return new Reduced(f.getAlarmKey(), AlarmType.valueOf(parts[0]), parts.length > 1 ? parts[1] : null,
					f.getLevel());
		}).toList();
	}

	/** 줄어든 빈도를 모두 원래대로. 지금 뒤에 보낸 알림부터 다시 센다 */
	public void reset(long userId) {
		var now = clock.instant();
		frequencies.findByUserIdOrderByAlarmKey(userId).forEach(f -> f.change(FrequencyLevel.FULL, now));
	}

}
