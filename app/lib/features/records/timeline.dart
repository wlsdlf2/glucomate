/// 하루 타임라인 응답 (`GET /timeline?date=`). 시각은 모두 UTC
library;

enum MealType {
  breakfast('BREAKFAST', '아침'),
  lunch('LUNCH', '점심'),
  dinner('DINNER', '저녁'),
  snack('SNACK', '간식');

  const MealType(this.code, this.label);

  final String code;
  final String label;

  /// 모르는 값이면 FormatException (그 항목만 건너뛴다)
  static MealType of(String code) =>
      values.firstWhere((v) => v.code == code, orElse: () => throw FormatException('unknown MealType'));
}

enum CarbsLevel {
  low('LOW', '적게'),
  medium('MEDIUM', '보통'),
  high('HIGH', '많이');

  const CarbsLevel(this.code, this.label);

  final String code;
  final String label;

  /// 모르는 값이면 FormatException (그 항목만 건너뛴다)
  static CarbsLevel of(String code) =>
      values.firstWhere((v) => v.code == code, orElse: () => throw FormatException('unknown CarbsLevel'));
}

enum GlucoseContext {
  fasting('FASTING', '공복 혈당'),
  beforeMeal('BEFORE_MEAL', '식전 혈당'),
  afterMeal('AFTER_MEAL', '식후 혈당'),
  bedtime('BEDTIME', '자기 전 혈당'),
  exercise('EXERCISE', '운동 전후 혈당'),
  other('OTHER', '혈당');

  const GlucoseContext(this.code, this.label);

  final String code;
  final String label;

  static GlucoseContext of(String code) => values.firstWhere((v) => v.code == code, orElse: () => other);
}

enum ExerciseKind {
  walk('WALK', '걷기'),
  run('RUN', '달리기'),
  strength('STRENGTH', '근력 운동'),
  cycle('CYCLE', '자전거'),
  other('OTHER', '운동');

  const ExerciseKind(this.code, this.label);

  final String code;
  final String label;

  static ExerciseKind of(String code) => values.firstWhere((v) => v.code == code, orElse: () => other);
}

enum ExerciseIntensity {
  light('LIGHT', '가벼움'),
  moderate('MODERATE', '보통'),
  hard('HARD', '힘듦');

  const ExerciseIntensity(this.code, this.label);

  final String code;
  final String label;

  /// 모르는 값이면 FormatException (그 항목만 건너뛴다)
  static ExerciseIntensity of(String code) =>
      values.firstWhere((v) => v.code == code, orElse: () => throw FormatException('unknown ExerciseIntensity'));
}

class Fasting {
  const Fasting({required this.recordId, required this.valueMgDl, required this.measuredAt});

  factory Fasting.fromJson(Map<String, dynamic> json) => Fasting(
    recordId: json['recordId'] as int,
    valueMgDl: json['valueMgDl'] as int,
    measuredAt: _instant(json['measuredAt']),
  );

  final int recordId;
  final int valueMgDl;
  final DateTime measuredAt;
}

class GlucosePoint {
  const GlucosePoint({required this.id, required this.valueMgDl, required this.measuredAt});

  factory GlucosePoint.fromJson(Map<String, dynamic> json) => GlucosePoint(
    id: json['id'] as int,
    valueMgDl: json['valueMgDl'] as int,
    measuredAt: _instant(json['measuredAt']),
  );

  final int id;
  final int valueMgDl;
  final DateTime measuredAt;
}

/// 식사-혈당 짝. 식전 · 식후 값 중 하나만 있을 수 있다
class MealPair {
  const MealPair({this.before, this.after});

  factory MealPair.fromJson(Map<String, dynamic> json) => MealPair(
    before: _optional(json['before'], GlucosePoint.fromJson),
    after: _optional(json['after'], GlucosePoint.fromJson),
  );

  final GlucosePoint? before;
  final GlucosePoint? after;
}

sealed class TimelineItem {
  const TimelineItem({required this.id, required this.version});

  final int id;
  final int version;

  /// 모르는 종류이거나 꼭 있어야 하는 값(끼니 · 운동 강도)을 모르면 null.
  /// 서버가 먼저 새 값을 보내도 그 항목만 빠지고 하루 타임라인은 보인다
  static TimelineItem? fromJson(Map<String, dynamic> json) {
    try {
      return switch (json['type']) {
        'MEAL' => MealItem.fromJson(json),
        'EXERCISE' => ExerciseItem.fromJson(json),
        'GLUCOSE' => GlucoseItem.fromJson(json),
        _ => null,
      };
    } on FormatException {
      return null;
    }
  }
}

class MealItem extends TimelineItem {
  const MealItem({
    required super.id,
    required super.version,
    required this.mealType,
    required this.eatenAt,
    this.menuText,
    this.carbsG,
    this.carbsLevel,
    this.fromNotification = false,
    this.pair,
    this.postMealAlarmAt,
  });

  factory MealItem.fromJson(Map<String, dynamic> json) => MealItem(
    id: json['id'] as int,
    version: json['version'] as int,
    mealType: MealType.of(json['mealType'] as String),
    eatenAt: _instant(json['eatenAt']),
    menuText: json['menuText'] as String?,
    carbsG: json['carbsG'] as int?,
    carbsLevel: CarbsLevel.values.where((v) => v.code == json['carbsLevel']).firstOrNull, // 모르는 값은 없는 것으로
    fromNotification: json['source'] == 'NOTIFICATION',
    pair: _optional(json['pair'], MealPair.fromJson),
    postMealAlarmAt: _optional(json['postMealAlarmAt'], _instant),
  );

  final MealType mealType;
  final DateTime eatenAt;
  final String? menuText;
  final int? carbsG;
  final CarbsLevel? carbsLevel;
  final bool fromNotification;
  final MealPair? pair;

  /// 예약된 식후 알림 시각. 지났거나 없으면 null
  final DateTime? postMealAlarmAt;

  bool get needsMenu => menuText == null || menuText!.trim().isEmpty;
}

class ExerciseItem extends TimelineItem {
  const ExerciseItem({
    required super.id,
    required super.version,
    required this.kind,
    required this.startedAt,
    required this.durationMin,
    required this.intensity,
    this.afterMeal = false,
  });

  factory ExerciseItem.fromJson(Map<String, dynamic> json) => ExerciseItem(
    id: json['id'] as int,
    version: json['version'] as int,
    kind: ExerciseKind.of(json['kind'] as String),
    startedAt: _instant(json['startedAt']),
    durationMin: json['durationMin'] as int,
    intensity: ExerciseIntensity.of(json['intensity'] as String),
    afterMeal: json['afterMeal'] as bool? ?? false,
  );

  final ExerciseKind kind;
  final DateTime startedAt;
  final int durationMin;
  final ExerciseIntensity intensity;

  /// 식사 뒤 정해진 시간 안에 시작한 운동인지 (서버 규칙)
  final bool afterMeal;
}

class GlucoseItem extends TimelineItem {
  const GlucoseItem({
    required super.id,
    required super.version,
    required this.valueMgDl,
    required this.measuredAt,
    required this.context,
    this.pairedMealId,
  });

  factory GlucoseItem.fromJson(Map<String, dynamic> json) => GlucoseItem(
    id: json['id'] as int,
    version: json['version'] as int,
    valueMgDl: json['valueMgDl'] as int,
    measuredAt: _instant(json['measuredAt']),
    context: GlucoseContext.of(json['context'] as String),
    pairedMealId: json['pairedMealId'] as int?,
  );

  final int valueMgDl;
  final DateTime measuredAt;
  final GlucoseContext context;

  /// 이 혈당을 식후 값으로 쓰는 다른 날(전날) 식사
  final int? pairedMealId;
}

class TimelineDay {
  const TimelineDay({required this.date, required this.items, this.fasting});

  factory TimelineDay.fromJson(Map<String, dynamic> json) {
    final date = DateTime.parse(json['date'] as String);
    return TimelineDay(
      date: DateTime(date.year, date.month, date.day),
      fasting: _optional(json['fasting'], Fasting.fromJson),
      items: [for (final item in json['items'] as List<dynamic>) ?TimelineItem.fromJson(item as Map<String, dynamic>)],
    );
  }

  /// 사용자 타임존의 날짜 (시 · 분 없음)
  final DateTime date;
  final Fasting? fasting;
  final List<TimelineItem> items;
}

DateTime _instant(Object? value) => DateTime.parse(value! as String).toUtc();

T? _optional<T, J>(Object? value, T Function(J) parse) => value == null ? null : parse(value as J);
