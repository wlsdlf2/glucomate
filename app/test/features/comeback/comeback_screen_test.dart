import 'package:flutter_test/flutter_test.dart';
import 'package:glucomate/core/api/api_exception.dart';
import 'package:glucomate/features/comeback/comeback.dart';
import 'package:glucomate/features/comeback/comeback_screen.dart';
import 'package:glucomate/features/notification/notification.dart';
import 'package:material_ui/material_ui.dart';
import 'package:mocktail/mocktail.dart';

import '../../support/screen_harness.dart';

void main() {
  late MockComebackApi api;
  late MockNotificationApi notifications;

  setUp(() {
    api = MockComebackApi();
    notifications = MockNotificationApi();
    when(api.checked).thenAnswer((_) async {});
    when(() => notifications.change(any(), any()))
        .thenAnswer((_) async => const NotificationSettings(items: [], reduced: []));
  });

  Future<void> pump(WidgetTester tester) => pumpScreen(
    tester,
    ComebackScreen(lastRecordedOn: DateTime(2026, 11, 18)),
    comebackApi: api,
    notificationApi: notifications,
    pushed: true,
  );

  Future<void> tap(WidgetTester tester, String key) async {
    await tester.ensureVisible(find.byKey(Key(key)));
    await tester.pumpAndSettle();
    await tester.tap(find.byKey(Key(key)));
    await tester.pumpAndSettle();
  }

  test('서버 응답을 읽는다', () {
    final comeback = Comeback.fromJson({'due': true, 'lastRecordedOn': '2026-11-18'});
    expect(comeback.due, isTrue);
    expect(comeback.lastRecordedOn, DateTime(2026, 11, 18));
    expect(Comeback.fromJson({'due': false, 'lastRecordedOn': null}).lastRecordedOn, isNull);
  });

  testWidgets('반갑게 맞고 마지막 기록 날짜를 보여 주며, 봤다고 한 번 알린다', (tester) async {
    await pump(tester);

    expect(find.text('다시 와줘서 반가워!'), findsOneWidget);
    expect(find.text('12월 16일'), findsOneWidget);
    expect(find.text('마지막 기록 11월 18일'), findsOneWidget);
    verify(api.checked).called(1);
  });

  testWidgets('이번 주 3번만으로 시작하면 알림을 바꾸지 않고 닫는다', (tester) async {
    await pump(tester);
    await tap(tester, 'comeback-start');

    verifyNever(() => notifications.change(any(), any()));
    expect(find.byKey(const Key('opener')), findsOneWidget);
  });

  testWidgets('공복만 재기를 고르면 끌 알림을 미리 알리고, 식후 · 끼니 확인만 끈다', (tester) async {
    await pump(tester);
    expect(find.textContaining('꺼 둘게요'), findsNothing);
    await tap(tester, 'comeback-fastingOnly');
    expect(find.textContaining('꺼 둘게요'), findsOneWidget);
    await tap(tester, 'comeback-start');

    verify(() => notifications.change('POST_MEAL', false)).called(1);
    verify(() => notifications.change('MEAL_CHECK', false)).called(1);
    verifyNoMoreInteractions(notifications);
  });

  testWidgets('복약 일정이 없으면 약만 챙기기를 보이지 않는다', (tester) async {
    await pump(tester);

    expect(find.byKey(const Key('comeback-medicationOnly')), findsNothing);
  });

  testWidgets('알림을 바꾸지 못하면 화면에 남아 다시 할 수 있다', (tester) async {
    when(() => notifications.change(any(), any())).thenThrow(const NetworkException());
    await pump(tester);
    await tap(tester, 'comeback-fastingOnly');
    await tap(tester, 'comeback-start');

    expect(find.byKey(const Key('screen-comeback')), findsOneWidget);
  });
}
