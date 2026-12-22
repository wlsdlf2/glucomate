import 'package:flutter_test/flutter_test.dart';
import 'package:glucomate/core/api/api_exception.dart';
import 'package:glucomate/features/dashboard/dashboard.dart';
import 'package:glucomate/features/dashboard/dashboard_api.dart';
import 'package:glucomate/features/dashboard/dashboard_screen.dart';
import 'package:glucomate/features/dashboard/fasting_chart.dart';
import 'package:material_ui/material_ui.dart';
import 'package:mocktail/mocktail.dart';

import '../../support/screen_harness.dart';

class _MockDashboardApi extends Mock implements DashboardApi {}

DashboardSummary _summary({
  List<(String, int)> fasting = const [('2026-12-14', 120), ('2026-12-15', 118), ('2026-12-16', 112)],
  int? change = -5,
}) => DashboardSummary.fromJson({
  'from': '2026-12-10',
  'to': '2026-12-16',
  'days': 7,
  'recordedDays': fasting.isEmpty ? 0 : 6,
  'fasting': {
    'target': {'min': 80, 'max': 130},
    'averageMgDl': fasting.isEmpty ? null : 117,
    'changeMgDl': change,
    'inRangeCount': fasting.length,
    'count': fasting.length,
    'days': [
      for (final (date, value) in fasting) {'date': date, 'valueMgDl': value},
    ],
  },
  'postMeal': {
    'target': {'min': 80, 'max': 180},
    'averageMgDl': fasting.isEmpty ? null : 151,
    'inRangeCount': fasting.isEmpty ? 0 : 9,
    'count': fasting.isEmpty ? 0 : 12,
  },
  'medication': {'taken': fasting.isEmpty ? 0 : 12, 'due': fasting.isEmpty ? 0 : 14},
});

void main() {
  group('한 줄 요약', () {
    for (final (change, text) in [
      (-5, '최근 7일 중 6일 기록했어요. 공복 평균이 그 앞 7일보다 5 낮아요.'),
      (3, '최근 7일 중 6일 기록했어요. 공복 평균이 그 앞 7일보다 3 높아요.'),
      (0, '최근 7일 중 6일 기록했어요. 공복 평균이 그 앞 7일과 같아요.'),
      (null, '최근 7일 중 6일 기록했어요.'),
    ]) {
      test('차이 $change', () => expect(_summary(change: change).line, text));
    }

    test('기록이 없으면 비교하지 않는다', () {
      expect(_summary(fasting: [], change: null).line, '최근 7일 동안 아직 기록이 없어요.');
    });
  });

  group('화면', () {
    late _MockDashboardApi api;

    setUp(() {
      api = _MockDashboardApi();
      when(() => api.summary(DashboardPeriod.week)).thenAnswer((_) async => _summary());
      when(() => api.summary(DashboardPeriod.month)).thenAnswer((_) async => _summary(fasting: [], change: null));
    });

    Future<void> pump(WidgetTester tester) =>
        pumpScreen(tester, const DashboardScreen(), overrides: [dashboardApiProvider.overrideWithValue(api)]);

    testWidgets('주간이 먼저 열리고 평균 · 범위 안 횟수 · 복약을 보인다', (tester) async {
      await pump(tester);

      expect(find.text('117'), findsOneWidget);
      expect(find.text('3/3'), findsOneWidget);
      expect(find.text('9/12'), findsOneWidget);
      expect(find.text('12/14'), findsOneWidget);
      expect(find.text('12.10 – 12.16'), findsOneWidget);
    });

    testWidgets('점을 누르면 그날 값을 보인다 (처음에는 가장 최근 값)', (tester) async {
      await pump(tester);
      expect(find.text('12월 16일 · 112'), findsOneWidget);

      // 7칸 중 12월 14일(5번째)
      final chart = tester.getRect(find.byKey(const Key('fasting-plot')));
      await tester.tapAt(Offset(chart.left + chart.width * 4.5 / 7, chart.center.dy));
      await tester.pumpAndSettle();

      expect(find.text('12월 14일 · 120'), findsOneWidget);
    });

    testWidgets('월간을 누르면 30일을 불러오고, 값이 없으면 – 와 안내를 보인다', (tester) async {
      await pump(tester);
      await tester.tap(find.text('월간'));
      await tester.pumpAndSettle();

      expect(find.text('–'), findsNWidgets(4));
      expect(find.text('이 기간에는 공복 기록이 없어요'), findsOneWidget);
    });

    testWidgets('못 불러오면 다시 시도할 수 있다', (tester) async {
      when(() => api.summary(DashboardPeriod.week)).thenThrow(const NetworkException());
      await pump(tester);

      when(() => api.summary(DashboardPeriod.week)).thenAnswer((_) async => _summary());
      await tester.tap(find.text('다시 시도'));
      await tester.pumpAndSettle();

      expect(find.byType(FastingChart), findsOneWidget);
    });
  });
}
