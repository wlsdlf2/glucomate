import 'package:glucomate/features/insight/insight_api.dart';
import 'package:mocktail/mocktail.dart';

class MockInsightApi extends Mock implements InsightApi {}

Map<String, dynamic> summaryJson({
  int id = 1,
  String type = 'I-02',
  String subjectKey = 'MEAL_TYPE',
  String title = '끼니별 반응',
  String headline = '지난 기록에서는 저녁 뒤 혈당이 가장 많이 올랐어요',
  int sampleSize = 19,
  String sampleUnit = 'MEAL',
  bool isNew = true,
}) => {
  'id': id,
  'type': type,
  'subjectKey': subjectKey,
  'title': title,
  'headline': headline,
  'sampleSize': sampleSize,
  'sampleUnit': sampleUnit,
  'periodStart': '2026-11-16',
  'periodEnd': '2026-12-16',
  'isNew': isNew,
};

Map<String, dynamic> detailJson({List<Map<String, dynamic>>? groups, String subjectKey = 'MEAL_TYPE'}) => {
  ...summaryJson(subjectKey: subjectKey),
  'groups':
      groups ??
      [
        {'key': 'BREAKFAST', 'label': '아침', 'value': 38, 'count': 6},
        {'key': 'LUNCH', 'label': '점심', 'value': 44, 'count': 5},
        {'key': 'DINNER', 'label': '저녁', 'value': 62, 'count': 8},
      ],
};

Map<String, dynamic> progressJson({
  String type = 'I-04',
  String title = '자주 먹는 메뉴 반응',
  int remaining = 1,
  String? menuName = '제육덮밥',
  int menuCount = 2,
}) => {'type': type, 'title': title, 'remaining': remaining, 'menuName': menuName, 'menuCount': menuCount};
