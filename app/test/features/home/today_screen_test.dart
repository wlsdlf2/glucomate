import 'package:flutter_test/flutter_test.dart';
import 'package:glucomate/features/home/today_screen.dart';
import 'package:glucomate/features/records/timeline.dart';
import 'package:material_ui/material_ui.dart';
import 'package:mocktail/mocktail.dart';

import '../../support/screen_harness.dart';
import '../records/timeline_fixture.dart';

void main() {
  late MockTimelineApi api;

  setUpAll(() => registerFallbackValue(DateTime(2000)));

  setUp(() => api = MockTimelineApi());

  testWidgets('날짜 제목과 말랑이 방, 오늘 할 일, 혈당 · 식사 적기 버튼을 보여 준다', (tester) async {
    when(() => api.day(any())).thenAnswer((_) async => TimelineDay.fromJson(dayJson()));

    await pumpScreen(tester, const TodayScreen(), timelineApi: api);

    expect(find.text('수요일, 12월 16일'), findsOneWidget);
    expect(find.byKey(const Key('mallang-room')), findsOneWidget);
    expect(find.text('오늘 할 일'), findsOneWidget);
    expect(find.text('혈당 적기'), findsOneWidget);
    expect(find.text('식사 적기'), findsOneWidget);
    verify(() => api.day(DateTime(2026, 12, 16))).called(1);
  });

  testWidgets('공복 혈당을 적었으면 타일에 완료와 시각 · 수치', (tester) async {
    when(() => api.day(any())).thenAnswer((_) async => TimelineDay.fromJson(dayJson(fasting: fastingJson())));

    await pumpScreen(tester, const TodayScreen(), timelineApi: api);

    final tile = find.byKey(const Key('task-fasting'));
    expect(find.descendant(of: tile, matching: find.text('공복 혈당')), findsOneWidget);
    expect(find.descendant(of: tile, matching: find.text('완료')), findsOneWidget);
    expect(find.descendant(of: tile, matching: find.text('07:42 · 112')), findsOneWidget);
  });

  testWidgets('공복 혈당을 아직 안 적었으면 타일에 안내 문구', (tester) async {
    when(() => api.day(any())).thenAnswer((_) async => TimelineDay.fromJson(dayJson()));

    await pumpScreen(tester, const TodayScreen(), timelineApi: api, now: DateTime(2026, 12, 16, 8));

    final tile = find.byKey(const Key('task-fasting'));
    expect(find.descendant(of: tile, matching: find.text('완료')), findsNothing);
    expect(find.descendant(of: tile, matching: find.text('일어나서 바로 재 봐요')), findsOneWidget);
    expect(find.text('좋은 아침!\n공복 혈당부터 적어 볼까?'), findsOneWidget);
  });

  testWidgets('별사탕 · 방 꾸미기 · 약 · 실험은 아직 보이지 않는다', (tester) async {
    when(() => api.day(any())).thenAnswer((_) async => TimelineDay.fromJson(dayJson()));

    await pumpScreen(tester, const TodayScreen(), timelineApi: api);

    for (final hidden in ['별사탕', '방 꾸미기', '약', '실험']) {
      expect(find.textContaining(hidden), findsNothing, reason: hidden);
    }
  });
}
