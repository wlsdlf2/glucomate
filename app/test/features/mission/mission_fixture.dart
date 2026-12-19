import 'package:glucomate/features/mission/mission_api.dart';
import 'package:mocktail/mocktail.dart';

class MockMissionApi extends Mock implements MissionApi {}

/// 서버 `MissionResponse` 모양. 기본은 저녁 탄수 실험(M-01) 제안
Map<String, dynamic> missionJson({
  int id = 11,
  String templateCode = 'M-01',
  String title = '저녁 탄수화물을 한 단계 줄이면 내 혈당은 어떨까?',
  String reason = '저녁 뒤 혈당이 가장 많이 오른다는 기록에서 골랐어요',
  String status = 'SUGGESTED',
  String? targetMealType = 'DINNER',
  String? targetLabel,
  bool linksMeal = true,
  String comparison = 'RISE',
  int targetCount = 3,
  int periodDays = 7,
  int successCount = 0,
  String? startDate,
  String? endDate,
  int? dayNumber,
  Map<String, dynamic>? baseline = const {'averageMgDl': 62, 'sampleSize': 8},
  bool resultChecked = false,
  int? insightId = 3,
}) => {
  'id': id,
  'templateCode': templateCode,
  'title': title,
  'reason': reason,
  'status': status,
  'targetMealType': targetMealType,
  'targetLabel': targetLabel,
  'linksMeal': linksMeal,
  'comparison': comparison,
  'targetCount': targetCount,
  'periodDays': periodDays,
  'successCount': successCount,
  'startDate': startDate,
  'endDate': endDate,
  'dayNumber': dayNumber,
  'baseline': baseline,
  'resultChecked': resultChecked,
  'insightId': insightId,
};

/// 진행 중: 12-14(월) 시작, 오늘 12-16(수) 3일째, 2번 함
Map<String, dynamic> inProgressJson({int id = 11, int successCount = 2}) => missionJson(
  id: id,
  status: 'IN_PROGRESS',
  successCount: successCount,
  startDate: '2026-12-14',
  endDate: '2026-12-20',
  dayNumber: 3,
);

Map<String, dynamic> detailJson({Map<String, dynamic>? mission}) => {
  'mission': mission ?? inProgressJson(),
  'days': [
    for (var d = 14; d <= 20; d++) {'date': '2026-12-$d', 'performed': d == 14 || d == 15},
  ],
  'meals': [
    {'mealId': 101, 'date': '2026-12-14', 'menuText': '닭가슴살 샐러드, 밥 반 공기', 'riseMgDl': 39},
    {'mealId': 102, 'date': '2026-12-15', 'menuText': null, 'riseMgDl': null},
  ],
};

Map<String, dynamic> resultJson({
  String status = 'COMPLETED',
  String comparison = 'RISE',
  String verdict = 'NOT_ENOUGH_DATA',
  Map<String, dynamic>? baseline = const {'averageMgDl': 62, 'sampleSize': 8},
  Map<String, dynamic>? result = const {'averageMgDl': 41, 'sampleSize': 2},
  int performedDays = 3,
  String message = '아직 차이를 말하기 어려워요',
}) => {
  'missionId': 11,
  'status': status,
  'comparison': comparison,
  'verdict': verdict,
  'baseline': baseline,
  'result': result,
  'performedDays': performedDays,
  'targetCount': 3,
  'message': message,
};
