import '../records/timeline.dart';
import '../records/timeline_rows.dart';

/// 혈당 입력. 수치 범위(20~600)는 서버 설정값이라 앱에서 다시 확인하지 않고 서버 안내를 보여 준다
class GlucoseForm {
  const GlucoseForm({
    required this.clientRequestId,
    required this.measuredAt,
    this.context = GlucoseContext.other,
    this.valueText = '',
    this.memo = '',
  });

  /// 화면을 열 때 한 번 만든 멱등 키. 다시 보내도 같은 값
  final String clientRequestId;
  final GlucoseContext context;
  final String valueText;
  final DateTime measuredAt;
  final String memo;

  int? get value => RegExp(r'^\d+$').hasMatch(valueText.trim()) ? int.parse(valueText.trim()) : null;

  bool get canSave => value != null;

  GlucoseForm copyWith({GlucoseContext? context, String? valueText, DateTime? measuredAt, String? memo}) => GlucoseForm(
    clientRequestId: clientRequestId,
    context: context ?? this.context,
    valueText: valueText ?? this.valueText,
    measuredAt: measuredAt ?? this.measuredAt,
    memo: memo ?? this.memo,
  );

  /// 저장 요청 내용 (멱등 키 · 입력 시각 빼고). 실패 뒤 내용이 바뀌었는지 볼 때 쓴다
  Map<String, Object?> get content =>
      toRequest(recordedAt: DateTime.utc(0))..removeWhere((key, _) => key == 'clientRequestId' || key == 'recordedAt');

  /// 같은 내용을 새 멱등 키로
  GlucoseForm withClientRequestId(String id) =>
      GlucoseForm(clientRequestId: id, context: context, valueText: valueText, measuredAt: measuredAt, memo: memo);

  Map<String, Object?> toRequest({required DateTime recordedAt}) => {
    'clientRequestId': clientRequestId,
    'valueMgDl': value,
    'measuredAt': _utc(measuredAt),
    'context': context.code,
    'memo': _blankToNull(memo),
    'recordedAt': _utc(recordedAt),
  };
}

/// 식사 입력. 메뉴 · 탄수 정도는 고르지 않아도 된다
class MealForm {
  const MealForm({
    required this.clientRequestId,
    required this.mealType,
    required this.eatenAt,
    this.menu = '',
    this.carbs,
  });

  final String clientRequestId;
  final MealType mealType;
  final String menu;
  final CarbsLevel? carbs;
  final DateTime eatenAt;

  MealForm copyWith({MealType? mealType, String? menu, DateTime? eatenAt}) => MealForm(
    clientRequestId: clientRequestId,
    mealType: mealType ?? this.mealType,
    menu: menu ?? this.menu,
    carbs: carbs,
    eatenAt: eatenAt ?? this.eatenAt,
  );

  /// 같은 것을 다시 누르면 고른 것이 풀린다
  MealForm toggleCarbs(CarbsLevel level) => MealForm(
    clientRequestId: clientRequestId,
    mealType: mealType,
    menu: menu,
    carbs: carbs == level ? null : level,
    eatenAt: eatenAt,
  );

  /// 저장 요청 내용 (멱등 키 · 입력 시각 빼고). 실패 뒤 내용이 바뀌었는지 볼 때 쓴다
  Map<String, Object?> get content =>
      toRequest(recordedAt: DateTime.utc(0))..removeWhere((key, _) => key == 'clientRequestId' || key == 'recordedAt');

  /// 같은 내용을 새 멱등 키로
  MealForm withClientRequestId(String id) =>
      MealForm(clientRequestId: id, mealType: mealType, menu: menu, carbs: carbs, eatenAt: eatenAt);

  Map<String, Object?> toRequest({required DateTime recordedAt}) => {
    'clientRequestId': clientRequestId,
    'mealType': mealType.code,
    'eatenAt': _utc(eatenAt),
    'menuText': _blankToNull(menu),
    'carbsLevel': carbs?.code,
    'source': 'APP',
    'recordedAt': _utc(recordedAt),
  };
}

/// 운동 입력. 시간 상한은 서버 설정값이라 서버 안내를 보여 준다
class ExerciseForm {
  const ExerciseForm({
    required this.clientRequestId,
    required this.startedAt,
    this.kind = ExerciseKind.walk,
    this.durationMin = 15,
    this.intensity = ExerciseIntensity.light,
  });

  final String clientRequestId;
  final ExerciseKind kind;
  final int durationMin;
  final ExerciseIntensity intensity;
  final DateTime startedAt;

  bool get canSave => durationMin >= 1;

  ExerciseForm copyWith({ExerciseKind? kind, int? durationMin, ExerciseIntensity? intensity, DateTime? startedAt}) =>
      ExerciseForm(
        clientRequestId: clientRequestId,
        kind: kind ?? this.kind,
        durationMin: durationMin ?? this.durationMin,
        intensity: intensity ?? this.intensity,
        startedAt: startedAt ?? this.startedAt,
      );

  /// 저장 요청 내용 (멱등 키 · 입력 시각 빼고). 실패 뒤 내용이 바뀌었는지 볼 때 쓴다
  Map<String, Object?> get content =>
      toRequest(recordedAt: DateTime.utc(0))..removeWhere((key, _) => key == 'clientRequestId' || key == 'recordedAt');

  /// 같은 내용을 새 멱등 키로
  ExerciseForm withClientRequestId(String id) => ExerciseForm(
    clientRequestId: id,
    kind: kind,
    durationMin: durationMin,
    intensity: intensity,
    startedAt: startedAt,
  );

  Map<String, Object?> toRequest({required DateTime recordedAt}) => {
    'clientRequestId': clientRequestId,
    'kind': kind.code,
    'startedAt': _utc(startedAt),
    'durationMin': durationMin,
    'intensity': intensity.code,
    'recordedAt': _utc(recordedAt),
  };
}

/// 끼니 기본값: 5~10시 아침, 11~15시 점심, 16~21시 저녁, 그 밖은 간식
MealType mealTypeFor(DateTime now) => switch (now.hour) {
  >= 5 && < 11 => MealType.breakfast,
  >= 11 && < 16 => MealType.lunch,
  >= 16 && < 22 => MealType.dinner,
  _ => MealType.snack,
};

/// 기록 시각 표시: "오늘 07:42", "어제 23:05", "12월 14일 08:00"
String recordTimeLabel(DateTime time, DateTime now) {
  final day = DateTime(time.year, time.month, time.day);
  final today = DateTime(now.year, now.month, now.day);
  final prefix = switch (today.difference(day).inDays) {
    0 => '오늘',
    1 => '어제',
    _ => '${time.month}월 ${time.day}일',
  };
  return '$prefix ${formatTime(time)}';
}

String _utc(DateTime time) => time.toUtc().toIso8601String();

String? _blankToNull(String text) => text.trim().isEmpty ? null : text.trim();

/// 다시 보낼 때 쓸 입력. 보내지 못한 뒤 내용이 그대로면 같은 멱등 키(서버에 이미 저장됐어도 같은 기록),
/// 내용을 고쳤으면 새 키 (같은 키 + 다른 내용은 서버가 409로 거절)
T formToSend<T>(T form, Map<String, Object?>? lastSent, Map<String, Object?> Function(T) content, T Function(T) renew) {
  if (lastSent == null) return form;
  final now = content(form);
  final same = now.length == lastSent.length && now.entries.every((e) => lastSent[e.key] == e.value);
  return same ? form : renew(form);
}
