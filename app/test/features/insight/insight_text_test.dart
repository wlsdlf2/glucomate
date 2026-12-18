import 'package:flutter_test/flutter_test.dart';
import 'package:glucomate/features/insight/insight.dart';

import 'insight_fixture.dart';

void main() {
  group('목록 카드', () {
    test('새로 생긴 인사이트는 제목 뒤에 "새로 생김"', () {
      expect(InsightSummary.fromJson(summaryJson()).cardLabel, '끼니별 반응 · 새로 생김');
      expect(InsightSummary.fromJson(summaryJson(isNew: false)).cardLabel, '끼니별 반응');
    });

    test('표본 수는 단위에 맞춰: 식사 · 측정 · 공복', () {
      expect(InsightSummary.fromJson(summaryJson(sampleSize: 19)).sampleLabel, '식사 19건');
      expect(InsightSummary.fromJson(summaryJson(sampleUnit: 'READING', sampleSize: 24)).sampleLabel, '측정 24건');
      expect(InsightSummary.fromJson(summaryJson(sampleUnit: 'FASTING', sampleSize: 12)).sampleLabel, '공복 12건');
    });
  });

  group('상세', () {
    test('식사 반응(I-01~I-04)은 상승폭에 부호를 붙이고 단위 설명은 상승폭', () {
      final detail = InsightDetail.fromJson(detailJson());
      expect(detail.chartCaption, '식후 평균 상승폭 · mg/dL');
      expect(detail.bars.map((b) => b.valueLabel), ['+38', '+44', '+62']);
      expect(
        InsightDetail.fromJson(
          detailJson(
            groups: [
              {'key': 'A', 'label': '많이', 'value': -3, 'count': 5},
            ],
          ),
        ).bars.single.valueLabel,
        '-3',
      );
    });

    test('가장 큰 막대만 강조하고, 길이는 가장 큰 값을 75%로 맞춘다', () {
      final bars = InsightDetail.fromJson(detailJson()).bars;
      expect(bars.map((b) => b.highlighted), [false, false, true]);
      expect(bars.last.fraction, closeTo(0.75, 0.001));
      expect(bars.first.fraction, closeTo(38 / 62 * 0.75, 0.001));
    });

    test('값이 0 이하인 막대도 보이게 최소 길이를 둔다', () {
      final bars = InsightDetail.fromJson(
        detailJson(
          groups: [
            {'key': 'A', 'label': '안 걸은 날', 'value': 0, 'count': 4},
            {'key': 'B', 'label': '걸은 날', 'value': -5, 'count': 4},
          ],
        ),
      ).bars;
      expect(bars.every((b) => b.fraction >= 0.04), isTrue);
    });

    test('값이 모두 0 이하이면 어느 막대도 강조하지 않는다', () {
      final bars = InsightDetail.fromJson(
        detailJson(
          groups: [
            {'key': 'A', 'label': '안 걸은 날', 'value': 0, 'count': 4},
            {'key': 'B', 'label': '걸은 날', 'value': -5, 'count': 4},
          ],
        ),
      ).bars;
      expect(bars.any((b) => b.highlighted), isFalse);
    });

    test('범위 밖 시간대(I-05)는 비율 %', () {
      final detail = InsightDetail.fromJson(
        detailJson(
          subjectKey: 'TIME_SLOT',
          groups: [
            {'key': 'DAWN', 'label': '새벽', 'value': 10, 'count': 5},
            {'key': 'EVENING', 'label': '저녁', 'value': 45, 'count': 11},
          ],
        ),
      );
      expect(detail.chartCaption, '목표 범위 밖 비율 · %');
      expect(detail.bars.map((b) => b.valueLabel), ['10%', '45%']);
    });

    test('공복 추이(I-06)는 평균 막대 두 개와, 목표 범위 안 비율은 따로 한 줄', () {
      final detail = InsightDetail.fromJson(
        detailJson(
          subjectKey: 'FASTING_TREND',
          groups: [
            {'key': 'RECENT', 'label': '최근 7일', 'value': 104, 'count': 6},
            {'key': 'PREVIOUS', 'label': '그 전 7일', 'value': 109, 'count': 5},
            {'key': 'RECENT_IN_RANGE_PERCENT', 'label': '최근 7일 목표 범위 안', 'value': 83, 'count': 6},
          ],
        ),
      );
      expect(detail.chartCaption, '공복 평균 · mg/dL');
      expect(detail.bars.map((b) => '${b.label} ${b.valueLabel}'), ['최근 7일 104', '그 전 7일 109']);
      expect(detail.extraLine, '최근 7일 목표 범위 안 83%');
    });

    test('전날 저녁(I-07)은 다음 날 공복 평균', () {
      final detail = InsightDetail.fromJson(
        detailJson(
          subjectKey: 'DINNER_TIME',
          groups: [
            {'key': 'BEFORE_CUTOFF', 'label': '20시 전', 'value': 101, 'count': 6},
            {'key': 'AFTER_CUTOFF', 'label': '20시 이후', 'value': 110, 'count': 6},
          ],
        ),
      );
      expect(detail.chartCaption, '다음 날 공복 평균 · mg/dL');
      expect(detail.bars.map((b) => b.valueLabel), ['101', '110']);
      expect(detail.extraLine, isNull);
    });

    test('기준 설명은 표본 단위에 맞춰', () {
      expect(InsightDetail.fromJson(detailJson()).basisLine, '식전·식후 혈당이 모두 있는 식사 19건 기준이에요. 기록이 더 쌓이면 달라질 수 있어요.');
      expect(
        InsightDetail.fromJson({...detailJson(), 'sampleUnit': 'READING', 'sampleSize': 24}).basisLine,
        '혈당 측정 24건 기준이에요. 기록이 더 쌓이면 달라질 수 있어요.',
      );
      expect(
        InsightDetail.fromJson({...detailJson(), 'sampleUnit': 'FASTING', 'sampleSize': 12}).basisLine,
        '공복 혈당 12건 기준이에요. 기록이 더 쌓이면 달라질 수 있어요.',
      );
    });
  });

  group('진행도', () {
    test('메뉴(I-04)는 열리는 횟수와 지금 횟수, 진행 막대', () {
      final p = InsightProgress.fromJson(progressJson());
      expect(p.line, '같은 메뉴를 3번 기록하면 열려요. 지금 제육덮밥 2번.');
      expect(p.fraction, closeTo(2 / 3, 0.001));
    });

    test('아직 메뉴를 적은 적이 없으면 횟수만', () {
      final p = InsightProgress.fromJson(progressJson(remaining: 3, menuName: null, menuCount: 0));
      expect(p.line, '같은 메뉴를 3번 기록하면 열려요.');
      expect(p.fraction, 0);
    });

    test('나머지 유형은 무엇이 몇 건 더 필요한지 (진행 막대 없음)', () {
      InsightProgress of(String type) =>
          InsightProgress.fromJson(progressJson(type: type, title: '', remaining: 7, menuName: null, menuCount: 0));
      expect(of('I-05').line, '혈당 기록이 7건 더 모이면 열려요.');
      expect(of('I-05').fraction, isNull);
      for (final type in ['I-01', 'I-02', 'I-03']) {
        expect(of(type).line, '식전·식후를 함께 잰 식사가 7건 더 모이면 열려요.');
      }
      for (final type in ['I-06', 'I-07']) {
        expect(of(type).line, '공복 혈당이 7건 더 모이면 열려요.');
      }
    });

    test('홈에는 가장 가까운 것 하나: "제목까지 n건(번) 남았어요"', () {
      final list = [
        InsightProgress.fromJson(
          progressJson(type: 'I-05', title: '목표 범위 밖 시간대', remaining: 7, menuName: null, menuCount: 0),
        ),
        InsightProgress.fromJson(progressJson(remaining: 1)),
      ];
      expect(nearestProgress(list)!.homeLine, '자주 먹는 메뉴 반응까지 1번 남았어요');
      expect(list.first.homeLine, '목표 범위 밖 시간대까지 7건 남았어요');
      expect(nearestProgress([]), isNull);
    });
  });
}
