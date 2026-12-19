/// 복약 일정 · 체크 (`/medication-schedules`, `/medication-logs`). 앱은 먹었는지만 적고 복용 방법은 안내하지 않는다
library;

import '../records/timeline.dart';
import '../records/timeline_rows.dart';

/// 일정 화면 안내 (디자인 Medication)
const medicationNotice = '알림과 잠금 화면에는 약 이름이 나오지 않아요. 앱은 드셨는지만 적고, 복용 방법은 의료진·약사 안내를 따르세요.';

enum MedicationSlot {
  wakeUp('WAKE_UP', '기상 직후'),
  beforeBreakfast('BEFORE_BREAKFAST', '아침 식전', MealType.breakfast),
  afterBreakfast('AFTER_BREAKFAST', '아침 식후', MealType.breakfast),
  afterLunch('AFTER_LUNCH', '점심 식후', MealType.lunch),
  beforeDinner('BEFORE_DINNER', '저녁 식전', MealType.dinner),
  afterDinner('AFTER_DINNER', '저녁 식후', MealType.dinner),
  bedtime('BEDTIME', '취침 전'),
  custom('CUSTOM', '직접 시각');

  const MedicationSlot(this.code, this.label, [this.meal]);

  final String code;
  final String label;

  /// 식사 흐름에 붙는 끼니 (식전 · 식후 시점)
  final MealType? meal;

  static MedicationSlot of(String code) => values.firstWhere((s) => s.code == code);
}

const _weekdays = ['월', '화', '수', '목', '금', '토', '일'];

/// 서버 `HH:mm:ss` → `HH:mm`
String? _time(Object? value) => value == null ? null : (value as String).substring(0, 5);

class MedicationSchedule {
  const MedicationSchedule({
    required this.id,
    required this.slot,
    required this.customTime,
    required this.labels,
    required this.repeat,
    required this.daysOfWeek,
  });

  factory MedicationSchedule.fromJson(Map<String, dynamic> json) => MedicationSchedule(
    id: (json['id'] as num).toInt(),
    slot: MedicationSlot.of(json['slot'] as String),
    customTime: _time(json['customTime']),
    labels: [for (final l in json['labels'] as List) l as String],
    repeat: json['repeat'] as String,
    daysOfWeek: [for (final d in json['daysOfWeek'] as List) (d as num).toInt()],
  );

  final int id;
  final MedicationSlot slot;
  final String? customTime;
  final List<String> labels;

  /// DAILY · DAYS_OF_WEEK · WEEKLY
  final String repeat;

  /// 1 = 월 ~ 7 = 일
  final List<int> daysOfWeek;

  String get title => slot == MedicationSlot.custom ? customTime ?? slot.label : slot.label;

  String get labelLine => labels.join(', ');

  String get repeatLine => switch (repeat) {
    'DAILY' => '매일',
    'WEEKLY' => '주 1회 · ${daysOfWeek.map((d) => _weekdays[d - 1]).join()}',
    _ => daysOfWeek.map((d) => _weekdays[d - 1]).join(' · '),
  };

  String get subtitle => [if (labels.isNotEmpty) labelLine, repeatLine].join(' · ');
}

/// 새 일정 입력
class MedicationScheduleInput {
  const MedicationScheduleInput({
    required this.slot,
    this.customTime,
    this.labels = const [],
    this.repeat = 'DAILY',
    this.daysOfWeek = const [],
  });

  final MedicationSlot slot;

  /// `HH:mm` (직접 시각일 때)
  final String? customTime;
  final List<String> labels;
  final String repeat;
  final List<int> daysOfWeek;

  Map<String, Object?> toJson() => {
    'slot': slot.code,
    'customTime': customTime,
    'labels': labels,
    'repeat': repeat,
    'daysOfWeek': daysOfWeek,
  };
}

class MedicationDayItem {
  const MedicationDayItem({
    required this.scheduleId,
    required this.slot,
    required this.customTime,
    required this.status,
    required this.checkedAt,
  });

  factory MedicationDayItem.fromJson(Map<String, dynamic> json) {
    final checkedAt = json['checkedAt'] as String?;
    return MedicationDayItem(
      scheduleId: (json['scheduleId'] as num).toInt(),
      slot: MedicationSlot.of(json['slot'] as String),
      customTime: _time(json['customTime']),
      status: json['status'] as String?,
      checkedAt: checkedAt == null ? null : DateTime.parse(checkedAt).toUtc(),
    );
  }

  final int scheduleId;
  final MedicationSlot slot;
  final String? customTime;

  /// TAKEN · MISSED, 체크 전이면 null
  final String? status;
  final DateTime? checkedAt;

  /// 홈 · 알림에는 약 이름(별칭) 대신 시점만
  String get title => '${slot == MedicationSlot.custom ? customTime ?? slot.label : slot.label} 약';

  String statusLine(DateTime Function(DateTime utc) toLocal) => switch (status) {
    'TAKEN' => '${formatTime(toLocal(checkedAt!))}에 먹었어요',
    'MISSED' => '못 먹었어요',
    _ => '먹었는지 체크해 주세요',
  };
}

class MedicationDay {
  const MedicationDay({required this.date, required this.items});

  factory MedicationDay.fromJson(Map<String, dynamic> json) => MedicationDay(
    date: DateTime.parse(json['date'] as String),
    items: [for (final i in json['items'] as List) MedicationDayItem.fromJson(i as Map<String, dynamic>)],
  );

  final DateTime date;
  final List<MedicationDayItem> items;
}

/// 그 끼니의 식전 · 식후 시점 중 아직 체크하지 않은 것
List<MedicationDayItem> mealFlowItems(List<MedicationDayItem> items, MealType meal) => [
  for (final i in items)
    if (i.slot.meal == meal && i.status == null) i,
];

String mealFlowQuestion(MedicationDayItem item) => '${item.slot.label} 약도 드셨어요?';
