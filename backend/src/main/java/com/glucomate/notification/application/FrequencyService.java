package com.glucomate.notification.application;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.glucomate.notification.domain.AlarmFacts;
import com.glucomate.notification.domain.AlarmType;
import com.glucomate.notification.domain.FrequencyLevel;
import com.glucomate.notification.store.NotificationFrequency;
import com.glucomate.notification.store.NotificationFrequencyRepository;
import com.glucomate.notification.store.NotificationLog;
import com.glucomate.notification.store.NotificationLogRepository;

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

	private final Clock clock;

	private final int ignoreStreak;

	FrequencyService(NotificationFrequencyRepository frequencies, NotificationLogRepository logs, Clock clock,
			@Value("${glucomate.alarm.ignore-streak}") int ignoreStreak) {
		if (ignoreStreak < 1) {
			throw new IllegalArgumentException("invalid ignore streak");
		}
		this.frequencies = frequencies;
		this.logs = logs;
		this.clock = clock;
		this.ignoreStreak = ignoreStreak;
	}

	public record Reduced(String key, AlarmType type, String mealType, FrequencyLevel level) {
	}

	/** 지난번 조절 뒤로 연속 무응답이 쌓인 알림을 한 단계 줄이고, 줄어든 빈도를 돌려준다 */
	public Map<String, AlarmFacts.Frequency> adjust(long userId, ZoneId zone) {
		var now = clock.instant();
		var saved = new HashMap<String, NotificationFrequency>();
		frequencies.findByUserIdOrderByAlarmKey(userId).forEach(f -> saved.put(f.getAlarmKey(), f));
		for (var pair : KEYS) {
			var key = FrequencyLevel.keyOf(AlarmType.valueOf(pair[0]), pair[1]);
			var current = saved.get(key);
			var level = current == null ? FrequencyLevel.FULL : current.getLevel();
			var since = current == null ? Instant.EPOCH : current.getAdjustedAt();
			var recent = pair[1] == null ? logs.findRecentSent(userId, pair[0], since, Limit.of(ignoreStreak))
					: logs.findRecentSentForMeal(userId, pair[0], pair[1], since, Limit.of(ignoreStreak));
			int ignored = recent.stream().allMatch(l -> l.getResponse() == null) ? recent.size() : 0;
			var next = level.afterIgnored(ignored, ignoreStreak);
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

	/** 알림에 처음 응답하면 그 알림 빈도를 한 단계 복구한다 */
	public void answered(long userId, NotificationLog log) {
		var key = FrequencyLevel.keyOf(AlarmType.valueOf(log.getType()), log.getMealType());
		if (key == null) {
			return;
		}
		frequencies.findById(new NotificationFrequency.Key(userId, key)).ifPresent(f -> {
			var next = f.getLevel().afterAnswered();
			if (next == FrequencyLevel.FULL) {
				frequencies.delete(f);
			}
			else {
				f.change(next, clock.instant());
			}
		});
	}

	@Transactional(readOnly = true)
	public List<Reduced> reduced(long userId) {
		return frequencies.findByUserIdOrderByAlarmKey(userId).stream().map(f -> {
			var parts = f.getAlarmKey().split(":");
			return new Reduced(f.getAlarmKey(), AlarmType.valueOf(parts[0]), parts.length > 1 ? parts[1] : null,
					f.getLevel());
		}).toList();
	}

	/** 줄어든 빈도를 모두 원래대로 */
	public void reset(long userId) {
		frequencies.deleteByUserId(userId);
	}

}
