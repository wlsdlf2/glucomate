import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';
import 'package:material_ui/material_ui.dart';

import '../../core/api/api_exception.dart';
import '../../core/theme/gm_colors.dart';
import '../../core/theme/gm_tokens.dart';
import '../../core/widgets/gm_button.dart';
import '../../core/widgets/mallang_room.dart';
import '../../core/widgets/room_item_art.dart';
import '../reward/star_balance.dart';
import '../reward/wallet_api.dart';
import 'room.dart';
import 'shop_api.dart';
import 'shop_screen.dart';

/// 방 꾸미기 경로
const roomPath = '/room';

/// 방 꾸미기 (디자인 Room): 가진 아이템을 눌러 놓거나 빼고, '이대로 저장'으로 바뀐 슬롯만 보낸다
class RoomScreen extends ConsumerStatefulWidget {
  const RoomScreen({super.key});

  @override
  ConsumerState<RoomScreen> createState() => _RoomScreenState();
}

class _RoomScreenState extends ConsumerState<RoomScreen> {
  RoomDraft? _draft;
  bool _saving = false;

  @override
  Widget build(BuildContext context) {
    final c = context.colors;
    final room = ref.watch(roomProvider);
    final balance = ref.watch(walletProvider).value?.balance;
    final state = room.value;
    if (state != null) _draft ??= RoomDraft(state.placements);
    final draft = _draft;
    return Scaffold(
      backgroundColor: c.bg,
      appBar: AppBar(
        backgroundColor: c.bg,
        title: Text('방 꾸미기', style: GmText.title.copyWith(color: c.ink)),
        actions: [
          if (balance != null) StarBalance(balance: balance),
          const SizedBox(width: GmSpace.s5),
        ],
      ),
      body: state == null || draft == null
          ? Center(
              child: room.hasError
                  ? TextButton(onPressed: () => ref.invalidate(roomProvider), child: const Text('다시 시도'))
                  : const CircularProgressIndicator(),
            )
          : Padding(
              padding: const EdgeInsets.symmetric(horizontal: GmSpace.s5),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.stretch,
                children: [
                  MallangRoom(
                    key: const Key('room-preview'),
                    height: 240,
                    placements: RoomState(placements: draft.placements, owned: state.owned).placedAssets,
                  ),
                  const SizedBox(height: GmSpace.s4),
                  Text('갖고 있는 소품 · 눌러서 놓거나 빼요', style: GmText.bodySm.copyWith(color: c.inkSoft)),
                  const SizedBox(height: GmSpace.s2),
                  Expanded(
                    child: ListView(
                      children: [
                        for (final item in state.owned)
                          _OwnedTile(
                            item: item,
                            placed: draft.placements.containsValue(item.code),
                            onTap: () => setState(() => draft.toggle(item)),
                          ),
                        TextButton(onPressed: () => context.push(shopPath), child: const Text('상점에서 더 보기')),
                      ],
                    ),
                  ),
                  GmButton(label: '이대로 저장', loading: _saving, onPressed: _saving ? null : () => _save(draft)),
                  const SizedBox(height: GmSpace.s3),
                ],
              ),
            ),
    );
  }

  Future<void> _save(RoomDraft draft) async {
    if (!draft.hasChanges) {
      Navigator.of(context).pop();
      return;
    }
    setState(() => _saving = true);
    final api = ref.read(shopApiProvider);
    try {
      for (final MapEntry(key: slot, value: code) in draft.changes().entries) {
        code == null ? await api.clear(slot) : await api.place(slot, code);
      }
      ref.invalidate(roomProvider);
      if (mounted) Navigator.of(context).pop();
    } on ApiException catch (e) {
      ref.invalidate(roomProvider);
      if (!mounted) return;
      setState(() {
        _saving = false;
        _draft = null;
      });
      ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(e.message)));
    }
  }
}

/// 슬롯 종류 이름 (디자인: '벽' · '바닥')
String _slotLabel(String slotType) => switch (slotType) {
  'WALL' => '벽',
  'FLOOR' => '바닥',
  'RUG' => '러그',
  'WALLPAPER' => '벽지',
  _ => '',
};

class _OwnedTile extends StatelessWidget {
  const _OwnedTile({required this.item, required this.placed, required this.onTap});

  final ShopItem item;
  final bool placed;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    final c = context.colors;
    return Padding(
      padding: const EdgeInsets.only(bottom: GmSpace.s2),
      child: Material(
        color: placed ? c.primaryTint : c.surface,
        borderRadius: BorderRadius.circular(GmRadius.md),
        child: InkWell(
          borderRadius: BorderRadius.circular(GmRadius.md),
          onTap: onTap,
          child: Padding(
            padding: const EdgeInsets.all(GmSpace.s3),
            child: Row(
              children: [
                RoomItemArt(assetKey: item.assetKey, size: 40),
                const SizedBox(width: GmSpace.s3),
                Expanded(
                  child: Text(item.name, style: GmText.bodyStrong.copyWith(color: c.ink)),
                ),
                Text(placed ? '놓았어요' : _slotLabel(item.slotType), style: GmText.label.copyWith(color: c.inkSoft)),
              ],
            ),
          ),
        ),
      ),
    );
  }
}
