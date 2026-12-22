import 'package:flutter/foundation.dart';

enum DashboardPeriod {
  week('주간', '최근 7일'),
  month('월간', '최근 30일');

  const DashboardPeriod(this.label, this.title);

  final String label;
  final String title;
}

/// 하루의 공복 값
@immutable
class FastingPoint {
  const FastingPoint(this.date, this.valueMgDl);

  final DateTime date;
  final int valueMgDl;
}

/// 목표 범위 안에 든 횟수 / 전체
@immutable
class RangeCount {
  const RangeCount({
    required this.min,
    required this.max,
    required this.average,
    required this.inRange,
    required this.count,
  });

  RangeCount._fromJson(Map<String, dynamic> json)
    : min = (json['target'] as Map<String, dynamic>)['min'] as int,
      max = (json['target'] as Map<String, dynamic>)['max'] as int,
      average = json['averageMgDl'] as int?,
      inRange = json['inRangeCount'] as int,
      count = json['count'] as int;

  final int min;
  final int max;

  /// 기록이 없으면 null
  final int? average;
  final int inRange;
  final int count;
}

/// 기간 요약 (`GET /dashboard/summary`)
@immutable
class DashboardSummary {
  DashboardSummary.fromJson(Map<String, dynamic> json)
    : from = DateTime.parse(json['from'] as String),
      to = DateTime.parse(json['to'] as String),
      days = json['days'] as int,
      recordedDays = json['recordedDays'] as int,
      fasting = RangeCount._fromJson(json['fasting'] as Map<String, dynamic>),
      fastingChange = (json['fasting'] as Map<String, dynamic>)['changeMgDl'] as int?,
      fastingDays = [
        for (final day in ((json['fasting'] as Map<String, dynamic>)['days'] as List).cast<Map<String, dynamic>>())
          FastingPoint(DateTime.parse(day['date'] as String), day['valueMgDl'] as int),
      ],
      postMeal = RangeCount._fromJson(json['postMeal'] as Map<String, dynamic>),
      medicationTaken = (json['medication'] as Map<String, dynamic>)['taken'] as int,
      medicationDue = (json['medication'] as Map<String, dynamic>)['due'] as int;

  final DateTime from;
  final DateTime to;
  final int days;
  final int recordedDays;
  final RangeCount fasting;

  /// 앞 기간 평균과의 차이. 비교할 만큼 기록이 없으면 null
  final int? fastingChange;
  final List<FastingPoint> fastingDays;
  final RangeCount postMeal;
  final int medicationTaken;
  final int medicationDue;

  /// 사실만 적고 좋다 · 나쁘다로 평가하지 않는다
  String get line {
    if (recordedDays == 0) return '최근 $days일 동안 아직 기록이 없어요.';
    final recorded = '최근 $days일 중 $recordedDays일 기록했어요.';
    return switch (fastingChange) {
      null => recorded,
      0 => '$recorded 공복 평균이 그 앞 $days일과 같아요.',
      final change => '$recorded 공복 평균이 그 앞 $days일보다 ${change.abs()} ${change < 0 ? '낮' : '높'}아요.',
    };
  }
}

/// '12.10'
String shortDate(DateTime date) => '${date.month}.${date.day}';
