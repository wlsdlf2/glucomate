/// 인사이트 목록 · 상세 · 진행도 (`GET /insights`, `/insights/{id}`, `/insights/progress`).
/// 화면 문구는 관찰만 말한다 (판단 · 지시 표현을 쓰지 않음)
library;

class InsightSummary {
  InsightSummary({
    required this.id,
    required this.type,
    required this.subjectKey,
    required this.title,
    required this.headline,
    required this.sampleSize,
    required this.sampleUnit,
    required this.isNew,
  });

  factory InsightSummary.fromJson(Map<String, dynamic> json) => InsightSummary(
    id: (json['id'] as num).toInt(),
    type: json['type'] as String,
    subjectKey: json['subjectKey'] as String,
    title: json['title'] as String,
    headline: json['headline'] as String,
    sampleSize: (json['sampleSize'] as num).toInt(),
    sampleUnit: json['sampleUnit'] as String,
    isNew: json['isNew'] as bool,
  );

  final int id;
  final String type;
  final String subjectKey;
  final String title;
  final String headline;
  final int sampleSize;

  /// MEAL(식전 · 식후 짝이 있는 식사) · READING(측정) · FASTING(공복)
  final String sampleUnit;
  final bool isNew;

  String get cardLabel => isNew ? '$title · 새로 생김' : title;

  String get sampleLabel => '${_unitWord(sampleUnit)} $sampleSize건';
}

String _unitWord(String unit) => switch (unit) {
  'READING' => '측정',
  'FASTING' => '공복',
  _ => '식사',
};

class InsightBar {
  InsightBar({
    required this.label,
    required this.count,
    required this.valueLabel,
    required this.fraction,
    required this.highlighted,
  });

  final String label;
  final int count;
  final String valueLabel;

  /// 막대 길이 (0~1)
  final double fraction;

  /// 가장 큰 값 (모두 0 이하이면 강조하지 않음)
  final bool highlighted;
}

class InsightDetail {
  InsightDetail({required this.summary, required this.groups});

  factory InsightDetail.fromJson(Map<String, dynamic> json) => InsightDetail(
    summary: InsightSummary.fromJson(json),
    groups: [
      for (final g in json['groups'] as List)
        (
          key: (g as Map<String, dynamic>)['key'] as String,
          label: g['label'] as String,
          value: (g['value'] as num).toInt(),
          count: (g['count'] as num).toInt(),
        ),
    ],
  );

  final InsightSummary summary;
  final List<({String key, String label, int value, int count})> groups;

  static const _percentSuffix = '_PERCENT';

  /// 가장 큰 막대 길이 (디자인: 가장 큰 값이 75%)
  static const _maxFraction = 0.75;

  /// 0 이하 값도 보이게
  static const _minFraction = 0.04;

  String get chartCaption => switch (summary.subjectKey) {
    'TIME_SLOT' => '목표 범위 밖 비율 · %',
    'FASTING_TREND' => '공복 평균 · mg/dL',
    'DINNER_TIME' || 'DINNER_CARBS' => '다음 날 공복 평균 · mg/dL',
    _ => '식후 평균 상승폭 · mg/dL',
  };

  bool get _isRise => !const {'TIME_SLOT', 'FASTING_TREND', 'DINNER_TIME', 'DINNER_CARBS'}.contains(summary.subjectKey);

  List<InsightBar> get bars {
    final shown = groups.where((g) => !g.key.endsWith(_percentSuffix)).toList();
    if (shown.isEmpty) return [];
    final max = shown.map((g) => g.value).reduce((a, b) => a > b ? a : b);
    return [
      for (final g in shown)
        InsightBar(
          label: g.label,
          count: g.count,
          valueLabel: _format(g.value),
          fraction: max <= 0 ? _minFraction : (g.value / max * _maxFraction).clamp(_minFraction, _maxFraction),
          highlighted: max > 0 && g.value == max,
        ),
    ];
  }

  String _format(int value) {
    if (summary.subjectKey == 'TIME_SLOT') return '$value%';
    if (_isRise) return value > 0 ? '+$value' : '$value';
    return '$value';
  }

  /// 막대로 그리지 않는 비율 (공복 추이의 목표 범위 안 비율)
  String? get extraLine {
    for (final g in groups) {
      if (g.key.endsWith(_percentSuffix)) return '${g.label} ${g.value}%';
    }
    return null;
  }

  String get basisLine {
    final n = summary.sampleSize;
    final basis = switch (summary.sampleUnit) {
      'READING' => '혈당 측정 $n건',
      'FASTING' => '공복 혈당 $n건',
      _ => '식전·식후 혈당이 모두 있는 식사 $n건',
    };
    return '$basis 기준이에요. 기록이 더 쌓이면 달라질 수 있어요.';
  }
}

class InsightProgress {
  InsightProgress({
    required this.type,
    required this.title,
    required this.remaining,
    required this.menuName,
    required this.menuCount,
  });

  factory InsightProgress.fromJson(Map<String, dynamic> json) => InsightProgress(
    type: json['type'] as String,
    title: json['title'] as String,
    remaining: (json['remaining'] as num).toInt(),
    menuName: json['menuName'] as String?,
    menuCount: (json['menuCount'] as num?)?.toInt() ?? 0,
  );

  final String type;
  final String title;
  final int remaining;
  final String? menuName;
  final int menuCount;

  bool get _isMenu => type == 'I-04';

  String get line {
    if (_isMenu) {
      final needed = menuCount + remaining;
      final now = menuName == null ? '' : ' 지금 $menuName $menuCount번.';
      return '같은 메뉴를 $needed번 기록하면 열려요.$now';
    }
    final what = switch (type) {
      'I-05' => '혈당 기록이',
      'I-06' || 'I-07' => '공복 혈당이',
      _ => '식전·식후를 함께 잰 식사가',
    };
    return '$what $remaining건 더 모이면 열려요.';
  }

  /// 진행 막대 (메뉴만: 전체 필요 수를 알 수 있음)
  double? get fraction {
    if (!_isMenu) return null;
    final needed = menuCount + remaining;
    return needed == 0 ? 0 : menuCount / needed;
  }

  String get homeLine => '$title까지 $remaining${_isMenu ? '번' : '건'} 남았어요';
}

/// 남은 수가 가장 적은 진행도 (같으면 앞의 것)
InsightProgress? nearestProgress(List<InsightProgress> list) {
  if (list.isEmpty) return null;
  return list.reduce((a, b) => b.remaining < a.remaining ? b : a);
}
