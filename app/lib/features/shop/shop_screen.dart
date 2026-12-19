import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';
import 'package:uuid/uuid.dart';

import '../../core/api/api_exception.dart';
import '../../core/theme/gm_colors.dart';
import '../../core/theme/gm_tokens.dart';
import '../../core/widgets/gm_button.dart';
import '../../core/widgets/room_item_art.dart';
import '../reward/star_balance.dart';
import '../reward/wallet_api.dart';
import 'room.dart';
import 'shop_api.dart';

/// 상점 경로
const shopPath = '/shop';

/// 상점 (디자인 Shop): 잔액, 아이템마다 가격 · 몇 개 더 · 갖고 있어요. 살 수 있는 아이템을 누르면 확인 뒤 구매
class ShopScreen extends ConsumerWidget {
  const ShopScreen({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final c = context.colors;
    final items = ref.watch(shopItemsProvider);
    final balance = ref.watch(walletProvider).value?.balance;
    return Scaffold(
      backgroundColor: c.bg,
      appBar: AppBar(
        backgroundColor: c.bg,
        title: Text('상점', style: GmText.title.copyWith(color: c.ink)),
        actions: [
          if (balance != null) StarBalance(balance: balance),
          const SizedBox(width: GmSpace.s5),
        ],
      ),
      body: ListView(
        padding: const EdgeInsets.symmetric(horizontal: GmSpace.s5),
        children: [
          switch (items) {
            AsyncData(:final value) => _ItemGrid(items: value, balance: balance),
            AsyncError() => _Retry(onRetry: () => ref.invalidate(shopItemsProvider)),
            _ => const Padding(
              padding: EdgeInsets.all(GmSpace.s5),
              child: Center(child: CircularProgressIndicator()),
            ),
          },
          const SizedBox(height: GmSpace.s4),
          Text('별사탕은 기록 · 복약 체크 · 실험으로만 모여요. 돈으로 사지 않아요.', style: GmText.bodySm.copyWith(color: c.inkSoft)),
          const SizedBox(height: GmSpace.s5),
        ],
      ),
    );
  }
}

class _ItemGrid extends ConsumerWidget {
  const _ItemGrid({required this.items, required this.balance});

  final List<ShopItem> items;
  final int? balance;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    return GridView.count(
      crossAxisCount: 2,
      shrinkWrap: true,
      physics: const NeverScrollableScrollPhysics(),
      mainAxisSpacing: GmSpace.s3,
      crossAxisSpacing: GmSpace.s3,
      childAspectRatio: 1.05,
      children: [
        for (final item in items)
          _ItemCard(
            item: item,
            label: shopLabel(item, balance: balance),
            onTap: _canBuy(item) ? () => _confirm(context, ref, item) : null,
          ),
      ],
    );
  }

  bool _canBuy(ShopItem item) => !item.owned && balance != null && item.price <= balance!;

  Future<void> _confirm(BuildContext context, WidgetRef ref, ShopItem item) async {
    final buy = await showModalBottomSheet<bool>(
      context: context,
      builder: (context) => _PurchaseSheet(item: item, balance: balance!),
    );
    if (buy != true || !context.mounted) return;
    // 응답을 못 받고 다시 사면 같은 키로 보내 두 번 빠지지 않게 한다 (산 뒤에 지운다)
    final keys = ref.read(purchaseKeysProvider);
    final key = keys.putIfAbsent(item.code, () => const Uuid().v4());
    try {
      await ref.read(shopApiProvider).purchase(item.code, key);
      keys.remove(item.code);
      ref
        ..invalidate(shopItemsProvider)
        ..invalidate(walletProvider)
        ..invalidate(roomProvider);
      if (context.mounted) {
        ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text('${item.name}을(를) 샀어요')));
      }
    } on ApiException catch (e) {
      if (context.mounted) ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(e.message)));
    }
  }
}

class _ItemCard extends StatelessWidget {
  const _ItemCard({required this.item, required this.label, required this.onTap});

  final ShopItem item;
  final String label;
  final VoidCallback? onTap;

  @override
  Widget build(BuildContext context) {
    final c = context.colors;
    final affordable = !item.owned && onTap != null;
    return Material(
      color: c.surface,
      borderRadius: BorderRadius.circular(GmRadius.lg),
      child: InkWell(
        borderRadius: BorderRadius.circular(GmRadius.lg),
        onTap: onTap,
        child: Padding(
          padding: const EdgeInsets.all(GmSpace.s3),
          child: Column(
            mainAxisAlignment: MainAxisAlignment.center,
            children: [
              RoomItemArt(assetKey: item.assetKey),
              const SizedBox(height: GmSpace.s2),
              Text(item.name, style: GmText.bodyStrong.copyWith(color: c.ink)),
              const SizedBox(height: GmSpace.s1),
              Row(
                mainAxisSize: MainAxisSize.min,
                children: [
                  if (affordable) ...[Icon(Icons.star_rounded, size: 16, color: c.star), const SizedBox(width: 2)],
                  Text(label, style: GmText.label.copyWith(color: item.owned ? c.doneInk : c.inkSoft)),
                ],
              ),
            ],
          ),
        ),
      ),
    );
  }
}

class _PurchaseSheet extends StatelessWidget {
  const _PurchaseSheet({required this.item, required this.balance});

  final ShopItem item;
  final int balance;

  @override
  Widget build(BuildContext context) {
    final c = context.colors;
    return SafeArea(
      child: Padding(
        padding: const EdgeInsets.all(GmSpace.s5),
        child: Column(
          mainAxisSize: MainAxisSize.min,
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            Row(
              children: [
                RoomItemArt(assetKey: item.assetKey, size: 48),
                const SizedBox(width: GmSpace.s3),
                Expanded(
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Text(item.name, style: GmText.cardTitle.copyWith(color: c.ink)),
                      Text(
                        afterPurchaseLine(item, balance: balance),
                        style: GmText.bodySm.copyWith(color: c.inkSoft),
                      ),
                    ],
                  ),
                ),
              ],
            ),
            const SizedBox(height: GmSpace.s4),
            GmButton(label: '별사탕 ${item.price}개로 사기', onPressed: () => Navigator.of(context).pop(true)),
          ],
        ),
      ),
    );
  }
}

class _Retry extends StatelessWidget {
  const _Retry({required this.onRetry});

  final VoidCallback onRetry;

  @override
  Widget build(BuildContext context) {
    final c = context.colors;
    return Padding(
      padding: const EdgeInsets.all(GmSpace.s5),
      child: Column(
        children: [
          Text('불러오지 못했어요', style: GmText.body.copyWith(color: c.ink)),
          TextButton(onPressed: onRetry, child: const Text('다시 시도')),
        ],
      ),
    );
  }
}
