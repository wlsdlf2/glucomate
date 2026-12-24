import '../records/timeline.dart';
import '../write/records_api.dart';

/// 알림 유형 이름 (서버 코드 → 화면)
const _typeLabels = {
  'MEDICATION': '복약',
  'FASTING': '공복 측정',
  'POST_MEAL': '식후 측정',
  'MEAL_CHECK': '끼니 확인',
  'MISSION': '이번 주 실험',
};

String alarmTypeLabel(String type) => _typeLabels[type] ?? type;

MealType? _meal(String code) => MealType.values.where((m) => m.code == code).firstOrNull;

class NotificationSettingItem {
  const NotificationSettingItem({required this.type, required this.enabled});

  factory NotificationSettingItem.fromJson(Map<String, dynamic> json) =>
      NotificationSettingItem(type: json['type'] as String, enabled: json['enabled'] as bool);

  final String type;
  final bool enabled;

  String get label => alarmTypeLabel(type);
}

/// 답이 없어 자동으로 줄어든 알림
class ReducedAlarm {
  const ReducedAlarm({required this.type, required this.mealType, required this.level});

  factory ReducedAlarm.fromJson(Map<String, dynamic> json) =>
      ReducedAlarm(type: json['type'] as String, mealType: json['mealType'] as String?, level: json['level'] as String);

  final String type;
  final String? mealType;
  final String level;

  String get line {
    final meal = mealType == null ? null : _meal(mealType!)?.label;
    final name = meal == null ? alarmTypeLabel(type) : '$meal ${alarmTypeLabel(type)}';
    return '$name · ${level == 'WEEKLY' ? '일주일에 한 번' : '이틀에 한 번'}';
  }
}

class NotificationSettings {
  const NotificationSettings({required this.items, required this.reduced});

  factory NotificationSettings.fromJson(Map<String, dynamic> json) => NotificationSettings(
    items: [
      for (final i in json['items'] as List<dynamic>) NotificationSettingItem.fromJson(i as Map<String, dynamic>),
    ],
    reduced: [for (final r in json['reduced'] as List<dynamic>) ReducedAlarm.fromJson(r as Map<String, dynamic>)],
  );

  final List<NotificationSettingItem> items;
  final List<ReducedAlarm> reduced;
}

/// 안전 안내 알림의 값. 수치는 로그에 남지 않게 경로가 아니라 화면 이동의 extra로 넘긴다
GlucoseSaved? noticeSavedFrom(Map<String, String> data) {
  final value = int.tryParse(data['value'] ?? '');
  final at = DateTime.tryParse(data['measuredAt'] ?? '');
  return value == null || at == null ? null : GlucoseSaved(valueMgDl: value, measuredAt: at.toUtc());
}

/// 알림을 누르면 갈 화면 (서버 알림 데이터의 type · mealType)
String pushRouteFor(Map<String, String> data) {
  switch (data['type']) {
    case 'LOW_NOTICE':
      return noticeSavedFrom(data) == null ? '/today' : '/safety/low';
    case 'HIGH_NOTICE':
      return noticeSavedFrom(data) == null ? '/today' : '/safety/very-high';
    case 'FASTING':
      return '/write/glucose?context=FASTING';
    case 'POST_MEAL':
      return '/write/glucose?context=AFTER_MEAL';
    case 'MEAL_CHECK':
      final meal = _meal(data['mealType'] ?? '');
      return meal == null ? '/write/meal' : '/write/meal?mealType=${meal.code}';
    default:
      return '/today';
  }
}
