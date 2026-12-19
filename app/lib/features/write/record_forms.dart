import '../records/timeline.dart';
import '../records/timeline_rows.dart';

/// 고치려고 불러온 혈당 기록 (기간 조회 응답의 한 건)
class GlucoseRecord {
  const GlucoseRecord({
    required this.id,
    required this.valueMgDl,
    required this.measuredAt,
    required this.context,
    required this.version,
    this.memo,
  });

  factory GlucoseRecord.fromJson(Map<String, dynamic> json) => GlucoseRecord(
    id: json['id'] as int,
    valueMgDl: json['valueMgDl'] as int,
    measuredAt: DateTime.parse(json['measuredAt'] as String).toUtc(),
    context: GlucoseContext.of(json['context'] as String),
    memo: json['memo'] as String?,
    version: json['version'] as int,
  );

  final int id;
  final int valueMgDl;
  final DateTime measuredAt;
  final GlucoseContext context;
  final String? memo;
  final int version;
}

/// 혈당 입력. 수치 범위(20~600)는 서버 설정값이라 앱에서 다시 확인하지 않고 서버 안내를 보여 준다.
/// 고칠 때는 [recordId] · [version]이 있다
class GlucoseForm {
  const GlucoseForm({
    required this.clientRequestId,
    required this.measuredAt,
    this.context = GlucoseContext.other,
    this.valueText = '',
    this.memo = '',
    this.recordId,
    this.version,
  });

  /// 원래 기록으로 채운다. 화면은 시각을 사용자 시각으로 바꿔 넣는다 (새로 적을 때와 같은 기준)
  factory GlucoseForm.edit(GlucoseRecord record) => GlucoseForm(
    clientRequestId: '',
    measuredAt: record.measuredAt,
    context: record.context,
    valueText: '${record.valueMgDl}',
    memo: record.memo ?? '',
    recordId: record.id,
    version: record.version,
  );

  final int? recordId;
  final int? version;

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
    recordId: recordId,
    version: version,
  );

  /// 저장 요청 내용 (멱등 키 · 입력 시각 빼고). 실패 뒤 내용이 바뀌었는지 볼 때 쓴다
  Map<String, Object?> get content =>
      toRequest(recordedAt: DateTime.utc(0))..removeWhere((key, _) => key == 'clientRequestId' || key == 'recordedAt');

  /// 같은 내용을 새 멱등 키로
  GlucoseForm withClientRequestId(String id) =>
      GlucoseForm(clientRequestId: id, context: context, valueText: valueText, measuredAt: measuredAt, memo: memo);

  /// `PATCH /glucose-records/{id}`: 수정 가능한 항목 전체 + 불러온 version
  Map<String, Object?> toUpdateRequest() => {
    'version': version,
    'valueMgDl': value,
    'measuredAt': _utc(measuredAt),
    'context': context.code,
    'memo': _blankToNull(memo),
  };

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
    this.carbsG,
    this.recordId,
    this.version,
    this.missionId,
  });

  /// 타임라인 값으로 채운다. 그램으로 적은 탄수는 정도를 새로 고르기 전까지 그대로 둔다
  factory MealForm.edit(MealItem meal) => MealForm(
    clientRequestId: '',
    mealType: meal.mealType,
    eatenAt: meal.eatenAt,
    menu: meal.menuText ?? '',
    carbs: meal.carbsLevel,
    carbsG: meal.carbsG,
    recordId: meal.id,
    version: meal.version,
  );

  /// 그램으로 적은 탄수 (고칠 때만. 앱에서는 정도만 고른다)
  final int? carbsG;
  final int? recordId;
  final int? version;

  final String clientRequestId;
  final MealType mealType;
  final String menu;
  final CarbsLevel? carbs;
  final DateTime eatenAt;

  /// '실험에 넣기'로 연결한 진행 중 실험 (새 기록만. 서버는 그 실험에서 이 식사를 센다)
  final int? missionId;

  /// 끼니를 바꾸면 실험 연결은 풀린다 (실험은 끼니마다 다름)
  MealForm copyWith({MealType? mealType, String? menu, DateTime? eatenAt}) => MealForm(
    clientRequestId: clientRequestId,
    mealType: mealType ?? this.mealType,
    menu: menu ?? this.menu,
    carbs: carbs,
    carbsG: carbsG,
    eatenAt: eatenAt ?? this.eatenAt,
    recordId: recordId,
    version: version,
    missionId: mealType == null || mealType == this.mealType ? missionId : null,
  );

  MealForm withMission(int? id) => MealForm(
    clientRequestId: clientRequestId,
    mealType: mealType,
    menu: menu,
    carbs: carbs,
    carbsG: carbsG,
    eatenAt: eatenAt,
    recordId: recordId,
    version: version,
    missionId: id,
  );

  /// 같은 것을 다시 누르면 고른 것이 풀린다. 정도를 고르면 그램으로 적은 값은 지운다 (둘 다 보내면 서버가 거절)
  MealForm toggleCarbs(CarbsLevel level) => MealForm(
    clientRequestId: clientRequestId,
    mealType: mealType,
    menu: menu,
    carbs: carbs == level ? null : level,
    carbsG: carbs == level ? carbsG : null,
    eatenAt: eatenAt,
    recordId: recordId,
    version: version,
    missionId: missionId,
  );

  /// 저장 요청 내용 (멱등 키 · 입력 시각 빼고). 실패 뒤 내용이 바뀌었는지 볼 때 쓴다
  Map<String, Object?> get content =>
      toRequest(recordedAt: DateTime.utc(0))..removeWhere((key, _) => key == 'clientRequestId' || key == 'recordedAt');

  /// 같은 내용을 새 멱등 키로
  MealForm withClientRequestId(String id) => MealForm(
    clientRequestId: id,
    mealType: mealType,
    menu: menu,
    carbs: carbs,
    eatenAt: eatenAt,
    missionId: missionId,
  );

  /// `PATCH /meal-records/{id}`: 수정 가능한 항목 전체 + 불러온 version (출처는 바꿀 수 없음)
  Map<String, Object?> toUpdateRequest() => {
    'version': version,
    'mealType': mealType.code,
    'eatenAt': _utc(eatenAt),
    'menuText': _blankToNull(menu),
    'carbsG': carbsG,
    'carbsLevel': carbs?.code,
  };

  Map<String, Object?> toRequest({required DateTime recordedAt}) => {
    'clientRequestId': clientRequestId,
    'mealType': mealType.code,
    'eatenAt': _utc(eatenAt),
    'menuText': _blankToNull(menu),
    'carbsLevel': carbs?.code,
    'source': 'APP',
    'recordedAt': _utc(recordedAt),
    if (missionId != null) 'missionId': missionId,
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
    this.recordId,
    this.version,
  });

  factory ExerciseForm.edit(ExerciseItem exercise) => ExerciseForm(
    clientRequestId: '',
    startedAt: exercise.startedAt,
    kind: exercise.kind,
    durationMin: exercise.durationMin,
    intensity: exercise.intensity,
    recordId: exercise.id,
    version: exercise.version,
  );

  final int? recordId;
  final int? version;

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
        recordId: recordId,
        version: version,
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

  /// `PATCH /exercise-records/{id}`: 수정 가능한 항목 전체 + 불러온 version
  Map<String, Object?> toUpdateRequest() => {
    'version': version,
    'kind': kind.code,
    'startedAt': _utc(startedAt),
    'durationMin': durationMin,
    'intensity': intensity.code,
  };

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
