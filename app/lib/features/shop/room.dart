/// 상점 아이템 (`GET /shop/items`, 방의 가진 아이템도 같은 모양)
class ShopItem {
  const ShopItem({
    required this.code,
    required this.kind,
    required this.name,
    required this.price,
    required this.slotType,
    required this.assetKey,
    required this.owned,
  });

  factory ShopItem.fromJson(Map<String, dynamic> json, {bool? owned}) => ShopItem(
    code: json['code'] as String,
    kind: json['kind'] as String,
    name: json['name'] as String,
    price: (json['price'] as int?) ?? 0,
    slotType: json['slotType'] as String,
    assetKey: json['assetKey'] as String,
    owned: owned ?? json['owned'] as bool,
  );

  final String code;
  final String kind;
  final String name;
  final int price;

  /// 놓일 자리 종류: WALLPAPER · RUG · WALL · FLOOR
  final String slotType;

  /// 앱이 그리는 그림의 키
  final String assetKey;
  final bool owned;

  ShopItem copyWith({bool? owned}) => ShopItem(
    code: code,
    kind: kind,
    name: name,
    price: price,
    slotType: slotType,
    assetKey: assetKey,
    owned: owned ?? this.owned,
  );
}

/// 방 (`GET /room`): 슬롯 → 아이템 코드, 가진 아이템
class RoomState {
  const RoomState({required this.placements, required this.owned});

  factory RoomState.fromJson(Map<String, dynamic> json) => RoomState(
    placements: {
      for (final p in (json['placements'] as List).cast<Map<String, dynamic>>())
        p['slot'] as String: p['itemCode'] as String,
    },
    owned: [for (final i in (json['owned'] as List).cast<Map<String, dynamic>>()) ShopItem.fromJson(i, owned: true)],
  );

  static const empty = RoomState(placements: {}, owned: []);

  final Map<String, String> placements;
  final List<ShopItem> owned;

  /// 슬롯 → 그림 키 (방 그림용)
  Map<String, String> get placedAssets {
    final assets = {for (final i in owned) i.code: i.assetKey};
    return {
      for (final e in placements.entries)
        if (assets[e.value] != null) e.key: assets[e.value]!,
    };
  }
}

/// 놓일 자리 종류마다 슬롯, 앞에서부터 채운다 (서버의 RoomSlot과 같은 목록)
const slotsByType = {
  'WALLPAPER': ['WALLPAPER'],
  'RUG': ['RUG'],
  'WALL': ['WALL_LEFT'],
  'FLOOR': ['FLOOR_LEFT', 'FLOOR_RIGHT'],
};

/// 상점 카드 아래 글: 가졌으면 '갖고 있어요', 살 수 있으면 가격, 모자라면 몇 개 더
/// 잔액을 아직 모르면(null: 불러오는 중 · 실패) 가격만 보여 준다
String shopLabel(ShopItem item, {required int? balance}) {
  if (item.owned) return '갖고 있어요';
  if (balance == null || item.price <= balance) return '${item.price}';
  return '${item.price - balance}개 더 모으면';
}

String afterPurchaseLine(ShopItem item, {required int balance}) {
  final left = balance - item.price;
  return left == 0 ? '사면 별사탕을 모두 써요' : '사면 별사탕 $left개가 남아요';
}

/// 방 꾸미기 화면에서 저장 전까지 고치는 배치
class RoomDraft {
  RoomDraft(Map<String, String> original) : _original = Map.of(original), placements = Map.of(original);

  final Map<String, String> _original;

  /// 슬롯 → 아이템 코드
  final Map<String, String> placements;

  /// 놓인 아이템이면 빼고, 아니면 맞는 빈 슬롯에(없으면 첫 맞는 슬롯과 바꿔) 놓는다
  void toggle(ShopItem item) {
    final placed = placements.entries.where((e) => e.value == item.code).map((e) => e.key).toList();
    if (placed.isNotEmpty) {
      placed.forEach(placements.remove);
      return;
    }
    final slots = slotsByType[item.slotType] ?? const <String>[];
    if (slots.isEmpty) return;
    final slot = slots.firstWhere((s) => !placements.containsKey(s), orElse: () => slots.first);
    placements[slot] = item.code;
  }

  /// 처음과 달라진 슬롯: 아이템 코드(놓기 · 바꾸기) 또는 null(비우기)
  Map<String, String?> changes() => {
    for (final slot in {..._original.keys, ...placements.keys})
      if (_original[slot] != placements[slot]) slot: placements[slot],
  };

  bool get hasChanges => changes().isNotEmpty;
}
