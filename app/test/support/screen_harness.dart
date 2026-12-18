import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:glucomate/core/clock.dart';
import 'package:glucomate/core/theme/app_theme.dart';
import 'package:glucomate/core/theme/gm_colors.dart';
import 'package:glucomate/features/insight/insight_api.dart';
import 'package:glucomate/features/records/timeline_api.dart';
import 'package:glucomate/features/write/records_api.dart';
import 'package:material_ui/material_ui.dart';
import 'package:mocktail/mocktail.dart';

class MockTimelineApi extends Mock implements TimelineApi {}

class MockRecordsApi extends Mock implements RecordsApi {}

class _EmptyInsightApi extends Mock implements InsightApi {
  _EmptyInsightApi() {
    when(list).thenAnswer((_) async => []);
    when(progress).thenAnswer((_) async => []);
  }
}

/// 서울 2026-12-16(수) 15:00
final testNow = DateTime(2026, 12, 16, 15);

/// 서울 시각으로 보여 준다 (UTC + 9). 기기 타임존과 상관없이 같은 결과가 나오게
DateTime toSeoul(DateTime utc) => utc.toUtc().add(const Duration(hours: 9));

/// 화면 하나를 테마 · 가짜 API · 고정 시각으로 띄운다. 보이는 시각은 서울 기준([toSeoul]),
/// 저장되는 시각까지 볼 때는 앱과 같은 기기 시각 변환(`toLocal: (utc) => utc.toLocal()`)을 넘긴다
/// [pushed]면 빈 첫 화면 위에 열어 '닫힘'을 확인할 수 있게 한다
Future<void> pumpScreen(
  WidgetTester tester,
  Widget screen, {
  TimelineApi? timelineApi,
  RecordsApi? recordsApi,
  InsightApi? insightApi,
  DateTime? now,
  DateTime Function()? clock,
  DateTime Function(DateTime utc)? toLocal,
  bool pushed = false,
}) async {
  await tester.pumpWidget(
    ProviderScope(
      overrides: [
        timelineApiProvider.overrideWithValue(timelineApi ?? MockTimelineApi()),
        recordsApiProvider.overrideWithValue(recordsApi ?? MockRecordsApi()),
        // 인사이트를 쓰지 않는 화면 테스트는 빈 목록 · 빈 진행도
        insightApiProvider.overrideWithValue(insightApi ?? _EmptyInsightApi()),
        clockProvider.overrideWithValue(clock ?? () => now ?? testNow),
        localTimeProvider.overrideWithValue(toLocal ?? toSeoul),
      ],
      child: MaterialApp(
        theme: buildAppTheme(GmThemeId.defaultTheme),
        home: pushed ? _Opener(screen: screen) : Scaffold(body: screen),
      ),
    ),
  );
  await tester.pumpAndSettle();
  if (pushed) {
    await tester.tap(find.byKey(const Key('open')));
    await tester.pumpAndSettle();
  }
}

/// 첫 화면: [screen]을 위에 연다
class _Opener extends StatelessWidget {
  const _Opener({required this.screen});

  final Widget screen;

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      key: const Key('opener'),
      body: Center(
        child: TextButton(
          key: const Key('open'),
          onPressed: () => Navigator.of(context).push(MaterialPageRoute<void>(builder: (_) => screen)),
          child: const Text('열기'),
        ),
      ),
    );
  }
}
