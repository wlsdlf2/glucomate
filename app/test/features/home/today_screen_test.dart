import 'package:flutter_test/flutter_test.dart';
import 'package:glucomate/features/home/today_screen.dart';
import 'package:glucomate/core/api/api_exception.dart';
import 'package:glucomate/features/records/timeline.dart';
import 'package:glucomate/features/reward/wallet.dart';
import 'package:material_ui/material_ui.dart';
import 'package:mocktail/mocktail.dart';

import '../../support/screen_harness.dart';
import '../insight/insight_fixture.dart';
import '../records/timeline_fixture.dart';

import 'package:glucomate/features/insight/insight.dart';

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

  testWidgets('방 위에 별사탕 잔액을 보여 준다', (tester) async {
    when(() => api.day(any())).thenAnswer((_) async => TimelineDay.fromJson(dayJson()));
    final wallets = MockWalletApi();
    when(wallets.wallet).thenAnswer((_) async => const Wallet(balance: 24, earnedToday: 4, dailyCap: 15, recent: []));

    await pumpScreen(tester, const TodayScreen(), timelineApi: api, walletApi: wallets);

    expect(find.descendant(of: find.byKey(const Key('star-balance')), matching: find.text('24')), findsOneWidget);
  });

  testWidgets('잔액을 못 불러오면 잔액 표시를 숨긴다', (tester) async {
    when(() => api.day(any())).thenAnswer((_) async => TimelineDay.fromJson(dayJson()));
    final wallets = MockWalletApi();
    when(wallets.wallet).thenAnswer((_) async => throw const NetworkException());

    await pumpScreen(tester, const TodayScreen(), timelineApi: api, walletApi: wallets);

    expect(find.byKey(const Key('star-balance')), findsNothing);
    expect(find.byKey(const Key('mallang-room')), findsOneWidget);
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

  testWidgets('앱을 켜 둔 채 자정이 지나 다시 돌아오면 날짜 · 말풍선 · 조회 날짜를 새로 잡는다 (PR #39 리뷰)', (tester) async {
    when(() => api.day(any())).thenAnswer((_) async => TimelineDay.fromJson(dayJson()));
    var now = DateTime(2026, 12, 16, 23, 50);

    await pumpScreen(tester, const TodayScreen(), timelineApi: api, clock: () => now);
    expect(find.text('수요일, 12월 16일'), findsOneWidget);

    now = DateTime(2026, 12, 17, 7, 10);
    // 앱을 내렸다가 다시 연다 (상태는 한 단계씩 바뀐다)
    for (final state in [
      AppLifecycleState.inactive,
      AppLifecycleState.hidden,
      AppLifecycleState.paused,
      AppLifecycleState.hidden,
      AppLifecycleState.inactive,
      AppLifecycleState.resumed,
    ]) {
      tester.binding.handleAppLifecycleStateChanged(state);
    }
    await tester.pumpAndSettle();

    expect(find.text('목요일, 12월 17일'), findsOneWidget);
    expect(find.text('좋은 아침!\n공복 혈당부터 적어 볼까?'), findsOneWidget);
    verify(() => api.day(DateTime(2026, 12, 17))).called(1);
  });

  testWidgets('방에 방 꾸미기 버튼이 있고, 약 · 실험은 아직 보이지 않는다', (tester) async {
    when(() => api.day(any())).thenAnswer((_) async => TimelineDay.fromJson(dayJson()));

    await pumpScreen(tester, const TodayScreen(), timelineApi: api);

    expect(find.text('방 꾸미기'), findsOneWidget);
    for (final hidden in ['약', '실험']) {
      expect(find.textContaining(hidden), findsNothing, reason: hidden);
    }
  });

  testWidgets('열리기 가장 가까운 인사이트 진행도를 보여 준다', (tester) async {
    when(() => api.day(any())).thenAnswer((_) async => TimelineDay.fromJson(dayJson()));
    final insightApi = MockInsightApi();
    when(insightApi.list).thenAnswer((_) async => []);
    when(insightApi.progress).thenAnswer(
      (_) async => [
        InsightProgress.fromJson(
          progressJson(type: 'I-05', title: '목표 범위 밖 시간대', remaining: 7, menuName: null, menuCount: 0),
        ),
        InsightProgress.fromJson(progressJson(remaining: 1)),
      ],
    );

    await pumpScreen(tester, const TodayScreen(), timelineApi: api, insightApi: insightApi);

    await tester.scrollUntilVisible(find.text('자주 먹는 메뉴 반응까지 1번 남았어요'), 200);
    expect(find.text('자주 먹는 메뉴 반응까지 1번 남았어요'), findsOneWidget);
  });

  testWidgets('열릴 인사이트가 없으면 진행도 카드도 없다', (tester) async {
    when(() => api.day(any())).thenAnswer((_) async => TimelineDay.fromJson(dayJson()));

    await pumpScreen(tester, const TodayScreen(), timelineApi: api);

    expect(find.byKey(const Key('insight-progress')), findsNothing);
  });
}
