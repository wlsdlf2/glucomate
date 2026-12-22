import 'package:flutter_test/flutter_test.dart';
import 'package:glucomate/features/home/today_screen.dart';
import 'package:glucomate/core/api/api_exception.dart';
import 'package:glucomate/features/records/timeline.dart';
import 'package:glucomate/features/reward/wallet.dart';
import 'package:material_ui/material_ui.dart';
import 'package:mocktail/mocktail.dart';

import '../../support/screen_harness.dart';
import '../insight/insight_fixture.dart';
import '../medication/medication_fixture.dart';
import '../mission/mission_fixture.dart';
import '../records/timeline_fixture.dart';

import 'package:glucomate/features/insight/insight.dart';
import 'package:glucomate/features/medication/medication.dart';
import 'package:glucomate/features/mission/mission.dart';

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

  testWidgets('방에 방 꾸미기 버튼이 있고, 약 · 실험은 없으면 보이지 않는다', (tester) async {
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

  group('실험 카드', () {
    Future<void> pumpWith(WidgetTester tester, List<Map<String, dynamic>> missions) async {
      when(() => api.day(any())).thenAnswer((_) async => TimelineDay.fromJson(dayJson()));
      final missionApi = MockMissionApi();
      when(missionApi.list).thenAnswer((_) async => missions.map(Mission.fromJson).toList());
      await pumpScreen(tester, const TodayScreen(), timelineApi: api, missionApi: missionApi);
      await tester.scrollUntilVisible(find.byKey(const Key('mission-card')), 200);
    }

    testWidgets('진행 중이면 며칠째와 제목', (tester) async {
      await pumpWith(tester, [missionJson(id: 5), inProgressJson()]);

      expect(find.text('3/7'), findsOneWidget);
      expect(find.text('이번 주 실험'), findsOneWidget);
      expect(find.text('저녁 탄수화물을 한 단계 줄이면 내 혈당은 어떨까?'), findsOneWidget);
    });

    testWidgets('결과를 아직 안 본 끝난 실험이 있으면 결과 안내가 먼저', (tester) async {
      await pumpWith(tester, [inProgressJson(), missionJson(id: 4, status: 'COMPLETED', successCount: 3)]);

      expect(find.text('실험 결과가 나왔어요'), findsOneWidget);
    });

    testWidgets('진행 중이 없고 제안만 있으면 제안 안내', (tester) async {
      await pumpWith(tester, [missionJson(), missionJson(id: 4, status: 'FAILED', resultChecked: true)]);

      expect(find.text('이번 주 실험 제안'), findsOneWidget);
      expect(find.text('저녁 탄수화물을 한 단계 줄이면 내 혈당은 어떨까?'), findsOneWidget);
    });
  });

  group('오늘 복약', () {
    testWidgets('오늘 해당하는 시점마다 타일, 먹었어요를 누르면 체크하고 완료와 시각', (tester) async {
      when(() => api.day(any())).thenAnswer((_) async => TimelineDay.fromJson(dayJson()));
      final meds = MockMedicationApi();
      var items = [logJson()];
      when(() => meds.day()).thenAnswer((_) async => MedicationDay.fromJson({'date': '2026-12-16', 'items': items}));
      when(() => meds.check(1, DateTime(2026, 12, 16), 'TAKEN', 'HOME')).thenAnswer((_) async {
        items = [logJson(status: 'TAKEN', checkedAt: '2026-12-16T06:00:00Z')];
      });

      await pumpScreen(tester, const TodayScreen(), timelineApi: api, medicationApi: meds);
      await tester.scrollUntilVisible(find.byKey(const Key('medication-1')), 200);
      expect(find.text('아침 식후 약'), findsOneWidget);
      expect(find.text('먹었는지 체크해 주세요'), findsOneWidget);

      await tester.tap(find.descendant(of: find.byKey(const Key('medication-1')), matching: find.text('먹었어요')));
      await tester.pumpAndSettle();

      verify(() => meds.check(1, DateTime(2026, 12, 16), 'TAKEN', 'HOME')).called(1);
      expect(find.text('15:00에 먹었어요'), findsOneWidget);
    });
  });
}
