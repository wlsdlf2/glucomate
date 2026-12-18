/// 타임라인 API 응답(JSON) 조각을 만드는 테스트 도우미. 시각은 UTC 문자열
Map<String, Object?> dayJson({
  String date = '2026-12-16',
  Map<String, Object?>? fasting,
  List<Object?> items = const [],
}) => {
  'date': date,
  'timezone': 'Asia/Seoul',
  'fasting': fasting,
  'items': items,
};

Map<String, Object?> fastingJson({
  int id = 1,
  int value = 112,
  String at = '2026-12-15T22:42:00Z',
}) => {'recordId': id, 'valueMgDl': value, 'measuredAt': at};

Map<String, Object?> pointJson(int id, int value, String at) => {
  'id': id,
  'valueMgDl': value,
  'measuredAt': at,
};

Map<String, Object?> mealJson({
  int id = 10,
  String mealType = 'BREAKFAST',
  String eatenAt = '2026-12-15T23:05:00Z',
  String? menuText = '토스트, 계란',
  int? carbsG,
  String? carbsLevel = 'MEDIUM',
  String source = 'APP',
  Map<String, Object?>? pair,
  String? postMealAlarmAt,
}) => {
  'type': 'MEAL',
  'id': id,
  'mealType': mealType,
  'eatenAt': eatenAt,
  'menuText': menuText,
  'carbsG': carbsG,
  'carbsLevel': carbsLevel,
  'source': source,
  'needsMenu': menuText == null || menuText.trim().isEmpty,
  'pair': pair,
  'postMealAlarmAt': postMealAlarmAt,
  'version': 0,
};

Map<String, Object?> pairJson({
  Map<String, Object?>? before,
  Map<String, Object?>? after,
  int? rise,
}) => {
  'before': before,
  'after': after,
  'riseMgDl': rise,
  'exerciseAfterMeal': false,
  'otherMealBetween': false,
};

Map<String, Object?> exerciseJson({
  int id = 20,
  String kind = 'WALK',
  String startedAt = '2026-12-16T10:40:00Z',
  int durationMin = 15,
  String intensity = 'LIGHT',
  bool afterMeal = true,
}) => {
  'type': 'EXERCISE',
  'id': id,
  'kind': kind,
  'startedAt': startedAt,
  'durationMin': durationMin,
  'intensity': intensity,
  'afterMeal': afterMeal,
  'version': 0,
};

Map<String, Object?> glucoseJson({
  int id = 30,
  int value = 120,
  String at = '2026-12-16T05:00:00Z',
  String context = 'OTHER',
  int? pairedMealId,
}) => {
  'type': 'GLUCOSE',
  'id': id,
  'valueMgDl': value,
  'measuredAt': at,
  'context': context,
  'pairedMealId': pairedMealId,
  'version': 0,
};
