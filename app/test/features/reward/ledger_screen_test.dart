import 'package:flutter_test/flutter_test.dart';
import 'package:glucomate/features/reward/ledger_screen.dart';
import 'package:glucomate/features/reward/wallet.dart';
import 'package:material_ui/material_ui.dart';
import 'package:mocktail/mocktail.dart';

import '../../support/screen_harness.dart';
import 'wallet_test.dart' show entryJson;

void main() {
  late MockWalletApi api;

  setUp(() {
    api = MockWalletApi();
    when(api.wallet).thenAnswer((_) async => const Wallet(balance: 24, earnedToday: 0, dailyCap: 15, recent: []));
  });

  LedgerPage page(List<Map<String, dynamic>> items, {String? next}) =>
      LedgerPage.fromJson({'items': items, 'nextCursor': next});

  testWidgets('받은 것과 쓴 것을 이유 · 날짜 · 수로 보여 준다', (tester) async {
    when(() => api.ledger(cursor: any(named: 'cursor'))).thenAnswer(
      (_) async => page([entryJson(9, 2), entryJson(8, -30, reason: 'PURCHASE'), entryJson(7, 1, reason: 'NEW_ONE')]),
    );

    await pumpScreen(tester, const LedgerScreen(), walletApi: api);

    expect(find.text('공복 혈당 기록'), findsOneWidget);
    expect(find.text('+2'), findsOneWidget);
    expect(find.text('방 꾸미기 아이템'), findsOneWidget);
    expect(find.text('−30'), findsOneWidget);
    expect(find.text('별사탕'), findsOneWidget);
    expect(find.text('12월 16일'), findsNWidgets(3));
    expect(find.byKey(const Key('ledger-more')), findsNothing);
  });

  testWidgets('더 보기를 누르면 다음 쪽을 이어 붙이고, 끝이면 버튼을 숨긴다', (tester) async {
    when(() => api.ledger(cursor: null)).thenAnswer((_) async => page([entryJson(9, 2)], next: 'c1'));
    when(() => api.ledger(cursor: 'c1')).thenAnswer((_) async => page([entryJson(3, 10, reason: 'WELCOME')]));

    await pumpScreen(tester, const LedgerScreen(), walletApi: api);
    await tester.tap(find.byKey(const Key('ledger-more')));
    await tester.pumpAndSettle();

    expect(find.text('공복 혈당 기록'), findsOneWidget);
    expect(find.text('시작 선물'), findsOneWidget);
    expect(find.byKey(const Key('ledger-more')), findsNothing);
  });

  testWidgets('내역이 없으면 안내를 보여 준다', (tester) async {
    when(() => api.ledger(cursor: any(named: 'cursor'))).thenAnswer((_) async => page([]));

    await pumpScreen(tester, const LedgerScreen(), walletApi: api);

    expect(find.text('기록하면 별사탕이 모여요'), findsOneWidget);
  });
}
