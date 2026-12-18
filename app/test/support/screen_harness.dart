import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:glucomate/core/clock.dart';
import 'package:glucomate/core/theme/app_theme.dart';
import 'package:glucomate/core/theme/gm_colors.dart';
import 'package:glucomate/features/records/timeline_api.dart';
import 'package:material_ui/material_ui.dart';
import 'package:mocktail/mocktail.dart';

class MockTimelineApi extends Mock implements TimelineApi {}

/// 서울 2026-12-16(수) 15:00
final testNow = DateTime(2026, 12, 16, 15);

/// 서울 시각으로 보여 준다 (UTC + 9). 기기 타임존과 상관없이 같은 결과가 나오게
DateTime toSeoul(DateTime utc) => utc.toUtc().add(const Duration(hours: 9));

/// 화면 하나를 테마 · 가짜 API · 고정 시각으로 띄운다
Future<void> pumpScreen(
  WidgetTester tester,
  Widget screen, {
  required TimelineApi timelineApi,
  DateTime? now,
  DateTime Function()? clock,
}) async {
  await tester.pumpWidget(
    ProviderScope(
      overrides: [
        timelineApiProvider.overrideWithValue(timelineApi),
        clockProvider.overrideWithValue(clock ?? () => now ?? testNow),
        localTimeProvider.overrideWithValue(toSeoul),
      ],
      child: MaterialApp(
        theme: buildAppTheme(GmThemeId.defaultTheme),
        home: Scaffold(body: screen),
      ),
    ),
  );
  await tester.pumpAndSettle();
}
