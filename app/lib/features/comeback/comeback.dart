/// 복귀 환영을 보일지 (`GET /comeback`)
class Comeback {
  const Comeback({required this.due, required this.lastRecordedOn});

  factory Comeback.fromJson(Map<String, dynamic> json) => Comeback(
    due: json['due'] as bool,
    lastRecordedOn: json['lastRecordedOn'] == null ? null : DateTime.parse(json['lastRecordedOn'] as String),
  );

  final bool due;

  /// 마지막으로 기록 · 복약 체크를 남긴 날
  final DateTime? lastRecordedOn;
}

/// 가벼운 목표 3안 (디자인 Comeback). 고른 목표에 없는 측정 알림은 끈다. 복약 알림은 사용자가 정한 일정이라 건드리지 않는다
enum ComebackGoal {
  threeTimes('이번 주 3번만', '식사나 혈당 아무거나', []),
  fastingOnly('공복만 재기', '아침 한 번', ['POST_MEAL', 'MEAL_CHECK']),
  medicationOnly('약만 챙기기', '복약 체크만', ['FASTING', 'POST_MEAL', 'MEAL_CHECK']);

  const ComebackGoal(this.label, this.detail, this.alarmsOff);

  final String label;
  final String detail;
  final List<String> alarmsOff;
}
