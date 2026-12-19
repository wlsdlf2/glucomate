import 'package:flutter_test/flutter_test.dart';
import 'package:glucomate/features/mission/mission.dart';

import 'mission_fixture.dart';

void main() {
  group('실험 문구', () {
    test('비교 기준: 식후 상승폭은 "평소 저녁 평균 +62", 공복은 "평소 공복 평균 112", 습관 실험 · 기준 없음은 없음', () {
      expect(Mission.fromJson(missionJson()).baselineLine, '평소 저녁 평균 +62');
      expect(
        Mission.fromJson(missionJson(templateCode: 'M-03', targetMealType: null, targetLabel: '짜장면')).baselineLine,
        '평소 짜장면 평균 +62',
      );
      expect(
        Mission.fromJson(
          missionJson(templateCode: 'M-07', comparison: 'FASTING', baseline: {'averageMgDl': 112, 'sampleSize': 5}),
        ).baselineLine,
        '평소 공복 평균 112',
      );
      expect(
        Mission.fromJson(missionJson(templateCode: 'M-06', comparison: 'HABIT', baseline: null)).baselineLine,
        isNull,
      );
      expect(Mission.fromJson(missionJson(baseline: null)).baselineLine, isNull);
    });

    test('기간 · 목표 · 진행', () {
      final m = Mission.fromJson(inProgressJson());
      expect(m.periodLine(DateTime(2026, 12, 16)), '7일 · 12월 20일까지');
      expect(Mission.fromJson(missionJson()).periodLine(DateTime(2026, 12, 16)), '7일 · 12월 22일까지');
      // 기간은 서버 설정(mission.default-days)을 따른다
      expect(Mission.fromJson(missionJson(periodDays: 5)).periodLine(DateTime(2026, 12, 16)), '5일 · 12월 20일까지');
      expect(m.goalLine, '3번만 해보기');
      expect(m.progressLine, '3번 중 2번 했어요');
      expect(m.dayLine, '이번 주 실험 · 3일째');
    });

    test('식사와 연결하는 실험은 끼니를 적을 때 체크, 습관 실험은 기록만으로', () {
      expect(Mission.fromJson(missionJson()).howToLine, startsWith('저녁을 적을 때 ‘실험에 넣기’만 체크하면 돼요.'));
      expect(
        Mission.fromJson(missionJson(templateCode: 'M-06', linksMeal: false, comparison: 'HABIT', targetMealType: null))
            .howToLine,
        startsWith('평소처럼 혈당을 적으면 돼요.'),
      );
    });

    test('남은 횟수 안내', () {
      expect(Mission.fromJson(inProgressJson(successCount: 2)).remainingLine, '한 번 더 하면 목표를 채워요.');
      expect(Mission.fromJson(inProgressJson(successCount: 0)).remainingLine, '3번 더 하면 목표를 채워요.');
    });

    test('결과 머리말: 목표를 채우면 모두 해냈다고, 못 채웠으면 한 횟수만', () {
      expect(MissionResult.fromJson(resultJson()).headline, '3번 모두 해냈어!');
      expect(MissionResult.fromJson(resultJson(status: 'FAILED', performedDays: 1)).headline, '3번 중 1번 했어요');
    });

    test('결과 값: 상승폭은 +, 공복은 숫자만, 표본 수와 함께', () {
      final r = MissionResult.fromJson(resultJson());
      expect(r.baselineValue, '+62');
      expect(r.resultValue, '+41');
      expect(r.baselineBasis, '실험 전 30일 · 8건');
      expect(r.resultBasis, '이번 주 · 2건');
      final f = MissionResult.fromJson(
        resultJson(comparison: 'FASTING', baseline: {'averageMgDl': 112, 'sampleSize': 5}, result: null),
      );
      expect(f.baselineValue, '112');
      expect(f.resultValue, '-');
    });

    test('표본이 적으면(판정이 NOT_ENOUGH_DATA) 우연일 수 있다는 안내', () {
      expect(MissionResult.fromJson(resultJson()).fewSamplesLine, isNotNull);
      expect(MissionResult.fromJson(resultJson(verdict: 'IMPROVED')).fewSamplesLine, isNull);
      expect(MissionResult.fromJson(resultJson(verdict: 'HABIT', comparison: 'HABIT')).fewSamplesLine, isNull);
    });

    test('쓰지 않는 말이 문구에 없다', () {
      final texts = [
        Mission.fromJson(missionJson()).howToLine,
        MissionResult.fromJson(resultJson()).fewSamplesLine!,
        Mission.fromJson(inProgressJson()).remainingLine,
      ];
      for (final word in ['예측', '치료', '개선 효과', '위험해요', '비정상', '용량', '복용']) {
        expect(texts.where((t) => t.contains(word)), isEmpty, reason: word);
      }
    });
  });
}
