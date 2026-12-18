import 'package:flutter_test/flutter_test.dart';
import 'package:glucomate/core/api/api_exception.dart';
import 'package:glucomate/features/insight/insight.dart';
import 'package:glucomate/features/insight/insight_detail_screen.dart';
import 'package:glucomate/features/insight/insight_screen.dart';
import 'package:material_ui/material_ui.dart';
import 'package:mocktail/mocktail.dart';

import '../../support/screen_harness.dart';
import 'insight_fixture.dart';

const _notice = '참고용 정보이며 의료진의 진단이나 지시를 대신하지 않습니다.';

void main() {
  late MockInsightApi api;

  setUp(() => api = MockInsightApi());

  void stub({List<Map<String, dynamic>> list = const [], List<Map<String, dynamic>> progress = const []}) {
    when(() => api.list()).thenAnswer((_) async => list.map(InsightSummary.fromJson).toList());
    when(() => api.progress()).thenAnswer((_) async => progress.map(InsightProgress.fromJson).toList());
  }

  group('목록', () {
    testWidgets('제목, 인사이트 카드(라벨 · 표본 수 · 한 줄), 잠긴 유형 진행도, 고지 문구', (tester) async {
      stub(list: [summaryJson()], progress: [progressJson()]);

      await pumpScreen(tester, const InsightScreen(), insightApi: api);

      expect(find.text('내 몸의 반응'), findsOneWidget);
      expect(find.text('끼니별 반응 · 새로 생김'), findsOneWidget);
      expect(find.text('식사 19건'), findsOneWidget);
      expect(find.text('지난 기록에서는 저녁 뒤 혈당이 가장 많이 올랐어요'), findsOneWidget);
      expect(find.text('자주 먹는 메뉴 반응'), findsOneWidget);
      expect(find.text('같은 메뉴를 3번 기록하면 열려요. 지금 제육덮밥 2번.'), findsOneWidget);
      expect(find.text(_notice), findsOneWidget);
    });

    testWidgets('아직 인사이트가 없으면 안내와 진행도만', (tester) async {
      stub(progress: [progressJson(type: 'I-05', title: '목표 범위 밖 시간대', remaining: 7, menuName: null, menuCount: 0)]);

      await pumpScreen(tester, const InsightScreen(), insightApi: api);

      expect(find.text('기록이 쌓이면 내 몸의 반응을 알려 줄게요'), findsOneWidget);
      expect(find.text('혈당 기록이 7건 더 모이면 열려요.'), findsOneWidget);
    });

    testWidgets('불러오지 못하면 다시 시도', (tester) async {
      when(() => api.list()).thenThrow(const NetworkException());
      when(() => api.progress()).thenAnswer((_) async => []);

      await pumpScreen(tester, const InsightScreen(), insightApi: api);
      expect(find.text('다시 시도'), findsOneWidget);

      stub(list: [summaryJson()]);
      await tester.tap(find.text('다시 시도'));
      await tester.pumpAndSettle();
      expect(find.text('끼니별 반응 · 새로 생김'), findsOneWidget);
    });
  });

  group('상세', () {
    testWidgets('제목, 한 줄 요약, 그룹별 막대와 값, 기준 설명, 고지 문구. 실험 제안은 아직 없다', (tester) async {
      when(() => api.detail(1)).thenAnswer((_) async => InsightDetail.fromJson(detailJson()));

      await pumpScreen(tester, const InsightDetailScreen(id: 1), insightApi: api);

      expect(find.text('끼니별 반응'), findsOneWidget);
      expect(find.text('지난 기록에서는 저녁 뒤 혈당이 가장 많이 올랐어요'), findsOneWidget);
      expect(find.text('식후 평균 상승폭 · mg/dL'), findsOneWidget);
      expect(find.text('+62'), findsOneWidget);
      expect(find.text('저녁'), findsOneWidget);
      expect(find.text('· 8건'), findsOneWidget);
      expect(find.textContaining('식사 19건 기준이에요'), findsOneWidget);
      expect(find.text(_notice), findsOneWidget);
      expect(find.textContaining('실험'), findsNothing);
    });

    testWidgets('없어진 인사이트(404)면 안내', (tester) async {
      when(() => api.detail(1)).thenThrow(
        const ServerException(statusCode: 404, code: 'NOT_FOUND', message: '요청한 정보를 찾을 수 없어요.'),
      );

      await pumpScreen(tester, const InsightDetailScreen(id: 1), insightApi: api);

      expect(find.text('기록이 바뀌어 이 인사이트가 사라졌어요.'), findsOneWidget);
      expect(find.text('다시 시도'), findsNothing);
    });
  });
}
