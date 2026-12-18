import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';

import '../../core/clock.dart';
import '../../core/theme/gm_colors.dart';
import '../../core/theme/gm_tokens.dart';
import '../records/timeline_rows.dart';
import '../write/write_widgets.dart';
import 'outbox.dart';
import 'outbox_providers.dart';

/// 보내지 못한 기록 목록 경로
const unsentPath = '/unsent';

/// 서버가 거절했거나 30일 넘게 못 보낸 기록. 건마다 다시 보내기 · 지우기
class UnsentScreen extends ConsumerWidget {
  const UnsentScreen({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final c = context.colors;
    ref.watch(outboxItemsProvider);
    final sender = ref.watch(outboxSenderProvider);
    final now = ref.watch(clockProvider)().toUtc();
    final toLocal = ref.watch(localTimeProvider);
    final items = sender.needsAttention(now);
    return Scaffold(
      backgroundColor: c.bg,
      appBar: AppBar(
        backgroundColor: c.bg,
        title: Text('보내지 못한 기록', style: GmText.title.copyWith(color: c.ink)),
      ),
      body: items.isEmpty
          ? Center(
              child: Text('보내지 못한 기록이 없어요', style: GmText.body.copyWith(color: c.ink)),
            )
          : ListView(
              padding: const EdgeInsets.symmetric(horizontal: GmSpace.s5),
              children: [
                Text('서버가 받지 않았거나 오래 보내지 못한 기록이에요. 다시 보내거나 지울 수 있어요.', style: GmText.bodySm.copyWith(color: c.inkSoft)),
                const SizedBox(height: GmSpace.s3),
                for (final item in items) ...[
                  _UnsentTile(item: item, label: unsentLabel(item, toLocal)),
                  const SizedBox(height: GmSpace.s2),
                ],
              ],
            ),
    );
  }
}

/// "12월 16일 07:40 · 공복 혈당 118"
String unsentLabel(OutboxItem item, DateTime Function(DateTime utc) toLocal) {
  final row = queuedRow(item, toLocal: toLocal);
  final detail = row.value ?? row.subtitle;
  return '${row.at.month}월 ${row.at.day}일 ${row.time} · ${row.title}${detail == null ? '' : ' $detail'}';
}

class _UnsentTile extends ConsumerWidget {
  const _UnsentTile({required this.item, required this.label});

  final OutboxItem item;
  final String label;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final c = context.colors;
    final sender = ref.read(outboxSenderProvider);
    return Container(
      padding: const EdgeInsets.all(GmSpace.s4),
      decoration: BoxDecoration(color: c.surface, borderRadius: BorderRadius.circular(GmRadius.md)),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text(label, style: GmText.body.copyWith(color: c.ink)),
          Row(
            mainAxisAlignment: MainAxisAlignment.end,
            children: [
              TextButton(onPressed: () => sender.retry(item.id), child: const Text('다시 보내기')),
              TextButton(
                onPressed: () async {
                  if (await confirmDelete(context)) await sender.discard(item.id);
                },
                child: const Text('지우기'),
              ),
            ],
          ),
        ],
      ),
    );
  }
}

/// 기록 탭 · 홈의 알림 띠. 누르면 보내지 못한 기록 목록으로
class UnsentBanner extends StatelessWidget {
  const UnsentBanner({super.key, required this.text, required this.onTap});

  final String text;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    final c = context.colors;
    return Material(
      color: c.rewardBg,
      borderRadius: BorderRadius.circular(GmRadius.md),
      child: InkWell(
        borderRadius: BorderRadius.circular(GmRadius.md),
        onTap: onTap,
        child: Padding(
          padding: const EdgeInsets.symmetric(horizontal: GmSpace.s4, vertical: GmSpace.s3),
          child: Row(
            children: [
              Expanded(
                child: Text(text, style: GmText.bodyStrong.copyWith(color: c.rewardInk)),
              ),
              Icon(Icons.chevron_right, color: c.rewardInk),
            ],
          ),
        ),
      ),
    );
  }
}
