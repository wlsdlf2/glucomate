import 'package:flutter_test/flutter_test.dart';
import 'package:glucomate/core/api/api_exception.dart';
import 'package:glucomate/features/reward/wallet.dart';
import 'package:glucomate/features/shop/room.dart';
import 'package:glucomate/features/shop/room_screen.dart';
import 'package:glucomate/features/shop/shop_screen.dart';
import 'package:material_ui/material_ui.dart';
import 'package:mocktail/mocktail.dart';

import '../../support/screen_harness.dart';

const items = [
  ShopItem(
    code: 'PLANT_MONSTERA',
    kind: 'PLANT',
    name: '몬스테라 화분',
    price: 20,
    slotType: 'FLOOR',
    assetKey: 'plant_monstera',
    owned: false,
  ),
  ShopItem(
    code: 'RUG_CLOUD',
    kind: 'RUG',
    name: '구름 러그',
    price: 30,
    slotType: 'RUG',
    assetKey: 'rug_cloud',
    owned: false,
  ),
  ShopItem(
    code: 'FRAME_STAR',
    kind: 'DECOR',
    name: '별 액자',
    price: 25,
    slotType: 'WALL',
    assetKey: 'frame_star',
    owned: true,
  ),
];

void main() {
  late MockShopApi shop;
  late MockWalletApi wallets;

  setUp(() {
    shop = MockShopApi();
    wallets = MockWalletApi();
    when(wallets.wallet).thenAnswer((_) async => const Wallet(balance: 24, earnedToday: 0, dailyCap: 15, recent: []));
    registerFallbackValue('');
  });

  group('상점', () {
    testWidgets('잔액과 아이템마다 가격 · 몇 개 더 · 갖고 있어요, 돈으로 사지 않는다는 안내', (tester) async {
      when(shop.items).thenAnswer((_) async => items);

      await pumpScreen(tester, const ShopScreen(), walletApi: wallets, shopApi: shop);

      expect(find.descendant(of: find.byKey(const Key('star-balance')), matching: find.text('24')), findsOneWidget);
      expect(find.text('몬스테라 화분'), findsOneWidget);
      expect(find.text('6개 더 모으면'), findsOneWidget);
      expect(find.text('갖고 있어요'), findsOneWidget);
      expect(find.text('별사탕은 기록 · 복약 체크 · 실험으로만 모여요. 돈으로 사지 않아요.', skipOffstage: false), findsOneWidget);
    });

    testWidgets('살 수 있는 아이템을 누르면 남는 별사탕을 알려 주고, 사면 갖고 있어요로 바뀐다', (tester) async {
      var bought = false;
      when(shop.items).thenAnswer(
        (_) async => [for (final i in items) i.code == 'PLANT_MONSTERA' && bought ? i.copyWith(owned: true) : i],
      );
      when(() => shop.purchase(any(), any())).thenAnswer((_) async {
        bought = true;
        return 4;
      });

      await pumpScreen(tester, const ShopScreen(), walletApi: wallets, shopApi: shop);
      await tester.tap(find.text('몬스테라 화분'));
      await tester.pumpAndSettle();

      expect(find.text('사면 별사탕 4개가 남아요'), findsOneWidget);
      await tester.tap(find.text('별사탕 20개로 사기'));
      await tester.pumpAndSettle();

      verify(() => shop.purchase('PLANT_MONSTERA', any())).called(1);
      expect(find.text('갖고 있어요'), findsNWidgets(2));
    });

    testWidgets('구매 응답을 못 받아 다시 사면 같은 clientRequestId로 보낸다 (두 번 빠지지 않게)', (tester) async {
      when(shop.items).thenAnswer((_) async => items);
      final keys = <String>[];
      var attempt = 0;
      when(() => shop.purchase(any(), any())).thenAnswer((invocation) async {
        keys.add(invocation.positionalArguments[1] as String);
        if (attempt++ == 0) throw const NetworkException();
        return 4;
      });

      await pumpScreen(tester, const ShopScreen(), walletApi: wallets, shopApi: shop);
      for (var i = 0; i < 2; i++) {
        await tester.tap(find.text('몬스테라 화분'));
        await tester.pumpAndSettle();
        await tester.tap(find.text('별사탕 20개로 사기'));
        await tester.pumpAndSettle();
      }

      expect(keys, hasLength(2));
      expect(keys[1], keys[0]);
    });

    testWidgets('잔액을 아직 모르면 가격만 보여 주고 사지 않는다', (tester) async {
      when(shop.items).thenAnswer((_) async => items);
      when(wallets.wallet).thenThrow(const NetworkException());

      await pumpScreen(tester, const ShopScreen(), walletApi: wallets, shopApi: shop);

      expect(find.textContaining('더 모으면'), findsNothing);
      expect(find.text('30'), findsOneWidget);
      await tester.tap(find.text('몬스테라 화분'));
      await tester.pumpAndSettle();
      expect(find.textContaining('로 사기'), findsNothing);
    });

    testWidgets('모자란 아이템은 눌러도 사지 않는다', (tester) async {
      when(shop.items).thenAnswer((_) async => items);

      await pumpScreen(tester, const ShopScreen(), walletApi: wallets, shopApi: shop);
      await tester.tap(find.text('구름 러그'));
      await tester.pumpAndSettle();

      expect(find.textContaining('로 사기'), findsNothing);
    });
  });

  group('방 꾸미기', () {
    testWidgets('가진 아이템을 눌러 놓고 이대로 저장하면 바뀐 슬롯만 보낸다', (tester) async {
      when(shop.room).thenAnswer(
        (_) async => const RoomState(
          placements: {'WALL_LEFT': 'FRAME_STAR'},
          owned: [
            ShopItem(
              code: 'FRAME_STAR',
              kind: 'DECOR',
              name: '별 액자',
              price: 25,
              slotType: 'WALL',
              assetKey: 'frame_star',
              owned: true,
            ),
            ShopItem(
              code: 'CUSHION',
              kind: 'FURNITURE',
              name: '쿠션',
              price: 25,
              slotType: 'FLOOR',
              assetKey: 'cushion',
              owned: true,
            ),
          ],
        ),
      );
      when(() => shop.place(any(), any())).thenAnswer((_) async {});
      when(() => shop.clear(any())).thenAnswer((_) async {});

      await pumpScreen(tester, const RoomScreen(), walletApi: wallets, shopApi: shop, pushed: true);
      await tester.tap(find.text('쿠션'));
      await tester.pump();
      await tester.tap(find.text('별 액자'));
      await tester.pump();
      await tester.tap(find.text('이대로 저장'));
      await tester.pumpAndSettle();

      verify(() => shop.place('FLOOR_LEFT', 'CUSHION')).called(1);
      verify(() => shop.clear('WALL_LEFT')).called(1);
      expect(find.byKey(const Key('opener')), findsOneWidget);
    });
  });
}
