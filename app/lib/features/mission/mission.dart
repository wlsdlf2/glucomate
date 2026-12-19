/// 한 주 실험 (`/missions`). 화면 문구는 관찰과 행동만 말한다 (판단 · 지시 표현을 쓰지 않음)
library;

import '../records/timeline.dart';

const _weekdays = ['월', '화', '수', '목', '금', '토', '일'];

String weekdayLabel(DateTime date) => _weekdays[date.weekday - 1];

String _monthDay(DateTime date) => '${date.month}월 ${date.day}일';

DateTime? _date(Object? value) => value == null ? null : DateTime.parse(value as String);

/// 평균 · 표본 수 (상승폭이면 식후 - 식전, 공복이면 공복 값)
class MissionAverage {
  const MissionAverage({required this.averageMgDl, required this.sampleSize});

  static MissionAverage? fromJson(Object? json) {
    if (json == null) return null;
    final map = json as Map<String, dynamic>;
    return MissionAverage(
      averageMgDl: (map['averageMgDl'] as num).toInt(),
      sampleSize: (map['sampleSize'] as num).toInt(),
    );
  }

  final int averageMgDl;
  final int sampleSize;
}

/// RISE(식후 상승폭) · FASTING(공복) · HABIT(기록 습관, 비교 없음)
String _valueLabel(String comparison, int value) =>
    comparison == 'RISE' ? (value >= 0 ? '+$value' : '$value') : '$value';

class Mission {
  const Mission({
    required this.id,
    required this.templateCode,
    required this.title,
    required this.reason,
    required this.status,
    required this.targetMealType,
    required this.targetLabel,
    required this.linksMeal,
    required this.comparison,
    required this.targetCount,
    required this.periodDays,
    required this.successCount,
    required this.startDate,
    required this.endDate,
    required this.dayNumber,
    required this.baseline,
    required this.resultChecked,
  });

  factory Mission.fromJson(Map<String, dynamic> json) {
    final mealType = json['targetMealType'] as String?;
    return Mission(
      id: (json['id'] as num).toInt(),
      templateCode: json['templateCode'] as String,
      title: json['title'] as String,
      reason: json['reason'] as String,
      status: json['status'] as String,
      targetMealType: mealType == null ? null : MealType.of(mealType),
      targetLabel: json['targetLabel'] as String?,
      linksMeal: json['linksMeal'] as bool,
      comparison: json['comparison'] as String,
      targetCount: (json['targetCount'] as num).toInt(),
      periodDays: (json['periodDays'] as num).toInt(),
      successCount: (json['successCount'] as num).toInt(),
      startDate: _date(json['startDate']),
      endDate: _date(json['endDate']),
      dayNumber: (json['dayNumber'] as num?)?.toInt(),
      baseline: MissionAverage.fromJson(json['baseline']),
      resultChecked: json['resultChecked'] as bool,
    );
  }

  final int id;
  final String templateCode;
  final String title;
  final String reason;
  final String status;
  final MealType? targetMealType;

  /// 메뉴 · 시간대 이름 (메뉴 실험 · 시간대 실험)
  final String? targetLabel;

  /// 식사를 '실험에 넣기'로 연결하는 실험
  final bool linksMeal;
  final String comparison;
  final int targetCount;

  /// 실험 기간 (서버 설정 mission.default-days)
  final int periodDays;
  final int successCount;
  final DateTime? startDate;
  final DateTime? endDate;
  final int? dayNumber;
  final MissionAverage? baseline;
  final bool resultChecked;

  bool get suggested => status == 'SUGGESTED';
  bool get inProgress => status == 'IN_PROGRESS';
  bool get ended => status == 'COMPLETED' || status == 'FAILED';

  String get _subject => targetLabel ?? targetMealType?.label ?? '식후';

  String? get baselineLine {
    final b = baseline;
    if (b == null || comparison == 'HABIT') return null;
    return comparison == 'FASTING'
        ? '평소 공복 평균 ${b.averageMgDl}'
        : '평소 $_subject 평균 ${_valueLabel(comparison, b.averageMgDl)}';
  }

  /// 제안은 오늘 시작한다고 보고 끝나는 날을 보인다
  String periodLine(DateTime today) {
    final end = endDate ?? today.add(Duration(days: periodDays - 1));
    return '$periodDays일 · ${_monthDay(end)}까지';
  }

  String get goalLine => '$targetCount번만 해보기';

  String get progressLine => '$targetCount번 중 $successCount번 했어요';

  String get dayLine => '이번 주 실험 · ${dayNumber ?? 1}일째';

  String get howToLine => linksMeal
      ? '${targetMealType == null ? '식사를' : '${targetMealType!.label}을'} 적을 때 ‘실험에 넣기’만 체크하면 돼요. 식후 2시간 혈당까지 있으면 결과에 쓰여요. 매일 안 해도 괜찮아요.'
      : '평소처럼 혈당을 적으면 돼요. 정한 때에 잰 날은 저절로 세요. 매일 안 해도 괜찮아요.';

  String get remainingLine {
    final left = targetCount - successCount;
    if (left <= 0) return '목표를 채웠어요.';
    return left == 1 ? '한 번 더 하면 목표를 채워요.' : '$left번 더 하면 목표를 채워요.';
  }
}

class MissionDay {
  const MissionDay({required this.date, required this.performed});

  final DateTime date;
  final bool performed;
}

class MissionMeal {
  const MissionMeal({required this.mealId, required this.date, required this.menuText, required this.riseMgDl});

  final int mealId;
  final DateTime date;
  final String? menuText;

  /// 식전 · 식후 짝이 모두 있을 때만
  final int? riseMgDl;

  String get dateLabel => '${_monthDay(date)} ${weekdayLabel(date)}';

  String get menuLabel => menuText ?? '메뉴 없음';

  String? get riseLabel => riseMgDl == null ? null : _valueLabel('RISE', riseMgDl!);
}

class MissionDetail {
  const MissionDetail({required this.mission, required this.days, required this.meals});

  factory MissionDetail.fromJson(Map<String, dynamic> json) => MissionDetail(
    mission: Mission.fromJson(json['mission'] as Map<String, dynamic>),
    days: [
      for (final d in json['days'] as List)
        MissionDay(
          date: DateTime.parse((d as Map<String, dynamic>)['date'] as String),
          performed: d['performed'] as bool,
        ),
    ],
    meals: [
      for (final m in json['meals'] as List)
        MissionMeal(
          mealId: ((m as Map<String, dynamic>)['mealId'] as num).toInt(),
          date: DateTime.parse(m['date'] as String),
          menuText: m['menuText'] as String?,
          riseMgDl: (m['riseMgDl'] as num?)?.toInt(),
        ),
    ],
  );

  final Mission mission;
  final List<MissionDay> days;
  final List<MissionMeal> meals;

  String get mealsTitle => '실험한 ${mission.targetMealType?.label ?? mission.targetLabel ?? '식사'}';
}

class MissionResult {
  const MissionResult({
    required this.missionId,
    required this.status,
    required this.comparison,
    required this.verdict,
    required this.baseline,
    required this.result,
    required this.performedDays,
    required this.targetCount,
    required this.message,
  });

  factory MissionResult.fromJson(Map<String, dynamic> json) => MissionResult(
    missionId: (json['missionId'] as num).toInt(),
    status: json['status'] as String,
    comparison: json['comparison'] as String,
    verdict: json['verdict'] as String,
    baseline: MissionAverage.fromJson(json['baseline']),
    result: MissionAverage.fromJson(json['result']),
    performedDays: (json['performedDays'] as num).toInt(),
    targetCount: (json['targetCount'] as num).toInt(),
    message: json['message'] as String,
  );

  final int missionId;
  final String status;
  final String comparison;

  /// IMPROVED · HIGHER · NO_CLEAR_DIFFERENCE · NOT_ENOUGH_DATA · HABIT
  final String verdict;
  final MissionAverage? baseline;
  final MissionAverage? result;
  final int performedDays;
  final int targetCount;

  /// 서버가 만든 결과 문장
  final String message;

  bool get hasComparison => comparison != 'HABIT';

  String get headline => status == 'COMPLETED' ? '$targetCount번 모두 해냈어!' : '$targetCount번 중 $performedDays번 했어요';

  String get baselineValue => baseline == null ? '-' : _valueLabel(comparison, baseline!.averageMgDl);

  String get resultValue => result == null ? '-' : _valueLabel(comparison, result!.averageMgDl);

  String get baselineBasis => '실험 전 30일 · ${baseline?.sampleSize ?? 0}건';

  String get resultBasis => '이번 주 · ${result?.sampleSize ?? 0}건';

  String? get fewSamplesLine => verdict == 'NOT_ENOUGH_DATA' ? '아직 기록이 적어 차이가 우연일 수도 있어요. 한 주 더 해보면 더 분명해져요.' : null;
}
