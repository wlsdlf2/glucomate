import 'package:flutter_test/flutter_test.dart';
import 'package:glucomate/features/home/today_screen.dart';
import 'package:glucomate/features/outbox/outbox.dart';
import 'package:glucomate/features/outbox/outbox_sender.dart';
import 'package:glucomate/features/outbox/unsent_screen.dart';
import 'package:glucomate/features/records/records_screen.dart';
import 'package:glucomate/features/records/timeline.dart';
import 'package:material_ui/material_ui.dart';
import 'package:mocktail/mocktail.dart';

import '../../support/memory_outbox_store.dart';
import '../../support/screen_harness.dart';
import '../records/timeline_fixture.dart';

void main() {
  late MemoryOutboxStore store;
  late OutboxSender outbox;
  late MockTimelineApi timeline;

  setUpAll(() => registerFallbackValue(DateTime(2000)));

  OutboxItem item(int id, {OutboxState state = OutboxState.pending, Duration age = const Duration(minutes: 5)}) =>
      OutboxItem(
        id: id,
        userId: 7,
        kind: OutboxKind.glucose,
        clientRequestId: 'k$id',
        body: const {'valueMgDl': 118, 'measuredAt': '2026-12-15T22:40:00Z', 'context': 'FASTING'},
        createdAt: testNow.toUtc().subtract(age),
        attempts: 0,
        nextAttemptAt: testNow.toUtc().add(const Duration(minutes: 5)),
        state: state,
        failureCode: state == OutboxState.failed ? 'VALIDATION_FAILED' : null,
      );

  setUp(() async {
    store = MemoryOutboxStore();
    outbox = memoryOutbox(store: store);
    timeline = MockTimelineApi();
    when(() => timeline.day(any())).thenAnswer((_) async => TimelineDay.fromJson(dayJson()));
  });

  testWidgets('기록 탭: 보내지 못한 기록이 있으면 위에 몇 건인지 알린다', (tester) async {
    store.items.add(item(1, state: OutboxState.failed));
    await outbox.load();

    await pumpScreen(tester, const RecordsScreen(), timelineApi: timeline, outbox: outbox);

    expect(find.text('보내지 못한 기록 1건'), findsOneWidget);
  });

  testWidgets('기록 탭: 보내는 중인 기록만 있으면 알리지 않는다', (tester) async {
    store.items.add(item(1));
    await outbox.load();

    await pumpScreen(tester, const RecordsScreen(), timelineApi: timeline, outbox: outbox);

    expect(find.textContaining('보내지 못한 기록'), findsNothing);
    expect(find.text('보내는 중'), findsOneWidget);
  });

  testWidgets('보내지 못한 기록 목록: 날짜 · 시각 · 내용, 다시 보내기 · 지우기(확인 뒤)', (tester) async {
    store.items.addAll([item(1, state: OutboxState.failed), item(2, state: OutboxState.failed)]);
    await outbox.load();

    await pumpScreen(tester, const UnsentScreen(), outbox: outbox);

    expect(find.text('12월 16일 07:40 · 공복 혈당 118'), findsNWidgets(2));

    await tester.tap(find.text('다시 보내기').first);
    await tester.pumpAndSettle();
    expect(store.items.firstWhere((i) => i.id == 1).state, OutboxState.pending);
    expect(find.text('12월 16일 07:40 · 공복 혈당 118'), findsOneWidget);

    await tester.tap(find.text('지우기'));
    await tester.pumpAndSettle();
    expect(find.text('이 기록을 지울까요?'), findsOneWidget);
    await tester.tap(find.descendant(of: find.byType(AlertDialog), matching: find.text('지우기')));
    await tester.pumpAndSettle();
    expect(store.items.map((i) => i.id), [1]);
    expect(find.text('보내지 못한 기록이 없어요'), findsOneWidget);
  });

  testWidgets('30일 넘게 못 보낸 기록은 보내는 중이어도 목록에 나오고 홈에서 알린다', (tester) async {
    store.items.add(item(1, age: const Duration(days: 31)));
    await outbox.load();

    await pumpScreen(tester, const TodayScreen(), timelineApi: timeline, outbox: outbox);
    expect(find.text('30일 넘게 보내지 못한 기록이 있어요'), findsOneWidget);

    await pumpScreen(tester, const UnsentScreen(), outbox: outbox);
    expect(find.text('12월 16일 07:40 · 공복 혈당 118'), findsOneWidget);
  });
}
