import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';

import '../../core/api/api_exception.dart';
import '../../core/theme/gm_colors.dart';
import '../../core/theme/gm_tokens.dart';
import '../../core/widgets/gm_button.dart';
import '../../core/widgets/show_error.dart';
import '../insight/insight_widgets.dart';
import 'star_balance.dart';
import 'wallet.dart';
import 'wallet_api.dart';

/// 별사탕 내역 경로
const ledgerPath = '/reward-ledger';

/// 마이 › 별사탕 내역: 받은 것과 쓴 것, 최근 순
class LedgerScreen extends ConsumerStatefulWidget {
  const LedgerScreen({super.key});

  @override
  ConsumerState<LedgerScreen> createState() => _LedgerScreenState();
}

class _LedgerScreenState extends ConsumerState<LedgerScreen> {
  /// 첫 쪽 다음에 더 불러온 것
  final _more = <LedgerEntry>[];
  String? _cursor;
  bool _busy = false;

  /// 첫 쪽이 새로 오면 뒤쪽은 버리고 다시 이어 간다
  LedgerPage? _first;

  Future<void> _loadMore(String cursor) async {
    final first = _first;
    setState(() => _busy = true);
    try {
      final page = await ref.read(walletApiProvider).ledger(cursor: cursor);
      if (!mounted || first != _first) return;
      setState(() {
        _more.addAll(page.items);
        _cursor = page.nextCursor;
      });
    } on ApiException catch (e) {
      if (mounted) showApiError(context, e);
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final c = context.colors;
    final page = ref.watch(ledgerProvider);
    final balance = ref.watch(walletProvider).value?.balance;
    final value = page.value;
    if (value != null && value != _first) {
      _first = value;
      _more.clear();
      _cursor = value.nextCursor;
    }
    final cursor = _cursor;
    return Scaffold(
      key: const Key('screen-ledger'),
      backgroundColor: c.bg,
      appBar: AppBar(
        backgroundColor: c.bg,
        title: Text('별사탕 내역', style: GmText.title.copyWith(color: c.ink)),
        actions: [
          if (balance != null)
            Padding(
              padding: const EdgeInsets.only(right: GmSpace.s5),
              child: StarBalance(balance: balance),
            ),
        ],
      ),
      body: Padding(
        padding: const EdgeInsets.symmetric(horizontal: GmSpace.s5),
        child: switch (page) {
          AsyncValue(value: final first?) when first.items.isEmpty => Center(
            child: Text('기록하면 별사탕이 모여요', style: GmText.body.copyWith(color: c.inkSoft)),
          ),
          AsyncValue(value: final first?) => ListView(
            children: [
              for (final entry in [...first.items, ..._more]) _EntryRow(entry: entry),
              if (cursor != null)
                Padding(
                  padding: const EdgeInsets.symmetric(vertical: GmSpace.s3),
                  child: GmButton.secondary(
                    key: const Key('ledger-more'),
                    label: '더 보기',
                    onPressed: _busy ? null : () => _loadMore(cursor),
                  ),
                ),
              const SizedBox(height: GmSpace.s5),
            ],
          ),
          AsyncValue(:final error?) => InsightError(error: error, onRetry: () => ref.invalidate(ledgerProvider)),
          _ => const Center(child: CircularProgressIndicator()),
        },
      ),
    );
  }
}

class _EntryRow extends StatelessWidget {
  const _EntryRow({required this.entry});

  final LedgerEntry entry;

  @override
  Widget build(BuildContext context) {
    final c = context.colors;
    final date = entry.localDate;
    return MergeSemantics(
      child: Padding(
        padding: const EdgeInsets.symmetric(vertical: GmSpace.s3),
        child: Row(
          children: [
            Expanded(
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Text(entry.label, style: GmText.bodyStrong.copyWith(color: c.ink)),
                  if (date != null)
                    Text('${date.month}월 ${date.day}일', style: GmText.bodySm.copyWith(color: c.inkSoft)),
                ],
              ),
            ),
            Text(entry.amountLabel, style: GmText.bodyStrong.copyWith(color: c.ink)),
          ],
        ),
      ),
    );
  }
}
