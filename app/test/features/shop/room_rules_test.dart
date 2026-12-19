import 'package:flutter_test/flutter_test.dart';
import 'package:glucomate/features/shop/room.dart';

ShopItem item(String code, String slotType, {int price = 20, bool owned = false}) =>
    ShopItem(code: code, kind: 'DECOR', name: code, price: price, slotType: slotType, assetKey: code, owned: owned);

void main() {
  group('상점 아이템 표시', () {
    test('가졌으면 갖고 있어요, 살 수 있으면 가격, 모자라면 몇 개 더 모아야 하는지', () {
      expect(shopLabel(item('A', 'FLOOR', owned: true), balance: 0), '갖고 있어요');
      expect(shopLabel(item('A', 'FLOOR', price: 20), balance: 24), '20');
      expect(shopLabel(item('A', 'FLOOR', price: 30), balance: 24), '6개 더 모으면');
      // 잔액을 아직 모르면(불러오는 중 · 실패) 가격만
      expect(shopLabel(item('A', 'FLOOR', price: 30), balance: null), '30');
    });

    test('사기 전 안내: 사면 남는 별사탕', () {
      expect(afterPurchaseLine(item('A', 'FLOOR', price: 20), balance: 24), '사면 별사탕 4개가 남아요');
      expect(afterPurchaseLine(item('A', 'FLOOR', price: 24), balance: 24), '사면 별사탕을 모두 써요');
    });
  });

  group('방 꾸미기 초안', () {
    test('놓이지 않은 아이템을 누르면 맞는 빈 슬롯에 놓는다 (왼쪽 바닥부터)', () {
      final draft = RoomDraft(const {});

      draft.toggle(item('PLANT', 'FLOOR'));
      draft.toggle(item('LAMP', 'FLOOR'));
      draft.toggle(item('FRAME', 'WALL'));

      expect(draft.placements, {'FLOOR_LEFT': 'PLANT', 'FLOOR_RIGHT': 'LAMP', 'WALL_LEFT': 'FRAME'});
    });

    test('놓인 아이템을 누르면 뺀다', () {
      final draft = RoomDraft(const {'FLOOR_LEFT': 'PLANT'});

      draft.toggle(item('PLANT', 'FLOOR'));

      expect(draft.placements, isEmpty);
    });

    test('맞는 슬롯이 다 찼으면 첫 슬롯의 아이템과 바꾼다', () {
      final draft = RoomDraft(const {'FLOOR_LEFT': 'PLANT', 'FLOOR_RIGHT': 'LAMP'});

      draft.toggle(item('CUSHION', 'FLOOR'));

      expect(draft.placements, {'FLOOR_LEFT': 'CUSHION', 'FLOOR_RIGHT': 'LAMP'});
    });

    test('놓을 슬롯이 없는 종류는 놓지 않는다', () {
      final draft = RoomDraft(const {});

      draft.toggle(item('SHELF_THING', 'SHELF'));

      expect(draft.placements, isEmpty);
    });

    test('저장할 때는 처음과 달라진 슬롯만: 놓기 · 바꾸기는 PUT, 빼기는 DELETE', () {
      final draft = RoomDraft(const {'FLOOR_LEFT': 'PLANT', 'RUG': 'RUG_CLOUD', 'WALL_LEFT': 'FRAME'});

      draft.toggle(item('PLANT', 'FLOOR')); // 빼기
      draft.toggle(item('CUSHION', 'FLOOR')); // 빈 왼쪽 바닥에
      draft.toggle(item('WALLPAPER', 'WALLPAPER')); // 새로

      expect(draft.changes(), {'FLOOR_LEFT': 'CUSHION', 'WALLPAPER': 'WALLPAPER'});
      expect(draft.hasChanges, isTrue);
    });

    test('빼기만 했으면 그 슬롯을 비운다 (null)', () {
      final draft = RoomDraft(const {'RUG': 'RUG_CLOUD'});

      draft.toggle(item('RUG_CLOUD', 'RUG'));

      expect(draft.changes(), {'RUG': null});
    });

    test('바뀐 게 없으면 저장할 것도 없다', () {
      final draft = RoomDraft(const {'RUG': 'RUG_CLOUD'});

      draft.toggle(item('RUG_CLOUD', 'RUG'));
      draft.toggle(item('RUG_CLOUD', 'RUG'));

      expect(draft.changes(), isEmpty);
      expect(draft.hasChanges, isFalse);
    });
  });
}
