/// 프로필 중 온보딩 · 마이에서 고치는 항목 (`GET /users/me`의 profile)
class UserProfile {
  const UserProfile({
    required this.fastingMin,
    required this.fastingMax,
    required this.postMealMin,
    required this.postMealMax,
    required this.fastingTime,
    required this.meals,
    required this.measureFrequency,
    this.diabetesType,
    this.primaryMeasure,
    this.usesMedication,
  });

  factory UserProfile.fromJson(Map<String, dynamic> json) {
    final fasting = json['fastingTarget'] as Map<String, dynamic>;
    final postMeal = json['postMealTarget'] as Map<String, dynamic>;
    return UserProfile(
      fastingMin: fasting['min'] as int,
      fastingMax: fasting['max'] as int,
      postMealMin: postMeal['min'] as int?,
      postMealMax: postMeal['max'] as int,
      fastingTime: _time(json['fastingTime']) ?? '07:30',
      meals: {for (final meal in mealTypes) meal: _time(json['${meal.toLowerCase()}Time'])},
      measureFrequency: json['measureFrequency'] as String? ?? 'DAILY_1_2',
      diabetesType: json['diabetesType'] as String?,
      primaryMeasure: json['primaryMeasure'] as String?,
      usesMedication: json['usesMedication'] as bool?,
    );
  }

  static const mealTypes = ['BREAKFAST', 'LUNCH', 'DINNER'];

  final int fastingMin;
  final int fastingMax;

  /// 식후 목표의 최솟값은 정하지 않을 수 있다
  final int? postMealMin;
  final int postMealMax;

  /// 'HH:mm'
  final String fastingTime;

  /// 끼니 → 'HH:mm', null = 안 먹음
  final Map<String, String?> meals;
  final String measureFrequency;
  final String? diabetesType;
  final String? primaryMeasure;
  final bool? usesMedication;

  /// 서버 'HH:mm:ss' → 'HH:mm'
  static String? _time(Object? value) => value == null ? null : (value as String).substring(0, 5);
}

const diabetesTypeLabels = {'TYPE2': '2형 당뇨', 'TYPE1': '1형 당뇨', 'PRE': '당뇨 전단계', 'OTHER': '기타', 'NONE': '말하지 않을래요'};

const measureFrequencyLabels = {
  'LESS_THAN_DAILY': '하루 1번 미만',
  'DAILY_1_2': '하루 1~2번',
  'DAILY_3_PLUS': '하루 3번 이상',
  'CGM': '연속혈당측정기',
};

const mealLabels = {'BREAKFAST': '아침', 'LUNCH': '점심', 'DINNER': '저녁'};
