import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';
import 'package:material_ui/material_ui.dart';

import '../../core/theme/gm_colors.dart';
import '../../core/theme/gm_tokens.dart';
import '../../core/widgets/mallang.dart';
import 'insight.dart';
import 'insight_api.dart';
import 'insight_widgets.dart';

/// 인사이트 상세 경로
String insightDetailPath(int id) => '/insights/$id';

/// S10 인사이트 목록 (디자인 Insight-List): 생긴 인사이트 카드, 아직 열리지 않은 유형의 진행도, 고지 문구
class InsightScreen extends ConsumerWidget {
  const InsightScreen({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final c = context.colors;
    final list = ref.watch(insightListProvider);
    final progress = ref.watch(insightProgressProvider).value ?? const <InsightProgress>[];
    Future<void> reload() {
      ref.invalidate(insightProgressProvider);
      return ref.refresh(insightListProvider.future);
    }

    return SafeArea(
      key: const Key('screen-insight'),
      bottom: false,
      child: Padding(
        padding: const EdgeInsets.symmetric(horizontal: GmSpace.s5),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            const SizedBox(height: GmSpace.s4),
            Row(
              children: [
                Expanded(
                  child: Text('내 몸의 반응', style: GmText.titleXl.copyWith(color: c.ink)),
                ),
                Text('최근 30일', style: GmText.bodySm.copyWith(color: c.inkSoft)),
              ],
            ),
            const SizedBox(height: GmSpace.s3),
            Expanded(
              child: switch (list) {
                AsyncValue(:final value?) => RefreshIndicator(
                  onRefresh: reload,
                  child: ListView(
                    children: [
                      if (value.isEmpty) const _EmptyCard(),
                      for (final insight in value) ...[
                        _InsightCard(insight: insight),
                        const SizedBox(height: GmSpace.s2),
                      ],
                      for (final p in [...progress]..sort((a, b) => a.remaining.compareTo(b.remaining))) ...[
                        _ProgressCard(progress: p),
                        const SizedBox(height: GmSpace.s2),
                      ],
                      const SizedBox(height: GmSpace.s1),
                      const InsightNotice(),
                      const SizedBox(height: GmSpace.s4),
                    ],
                  ),
                ),
                AsyncValue(:final error?) => InsightError(error: error, onRetry: reload),
                _ => const Center(child: CircularProgressIndicator()),
              },
            ),
          ],
        ),
      ),
    );
  }
}

class _InsightCard extends StatelessWidget {
  const _InsightCard({required this.insight});

  final InsightSummary insight;

  @override
  Widget build(BuildContext context) {
    final c = context.colors;
    return Material(
      color: c.surface,
      borderRadius: BorderRadius.circular(GmRadius.lg),
      child: InkWell(
        borderRadius: BorderRadius.circular(GmRadius.lg),
        onTap: () => context.push(insightDetailPath(insight.id)),
        child: Padding(
          padding: const EdgeInsets.symmetric(horizontal: GmSpace.s4, vertical: 14),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Row(
                children: [
                  Expanded(
                    child: Text(insight.cardLabel, style: GmText.label.copyWith(color: c.inkSoft)),
                  ),
                  Text(
                    insight.sampleLabel,
                    style: GmText.label.copyWith(color: c.inkSoft, fontWeight: FontWeight.w400),
                  ),
                ],
              ),
              const SizedBox(height: 6),
              Text(insight.headline, style: GmText.cardTitle.copyWith(color: c.ink, fontSize: 17)),
            ],
          ),
        ),
      ),
    );
  }
}

class _ProgressCard extends StatelessWidget {
  const _ProgressCard({required this.progress});

  final InsightProgress progress;

  @override
  Widget build(BuildContext context) {
    final c = context.colors;
    final fraction = progress.fraction;
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: GmSpace.s4, vertical: 14),
      decoration: BoxDecoration(color: c.primaryTint, borderRadius: BorderRadius.circular(GmRadius.lg)),
      child: Row(
        children: [
          const Mallang(width: 52),
          const SizedBox(width: GmSpace.s3),
          Expanded(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text(progress.title, style: GmText.label.copyWith(color: c.inkSoft)),
                const SizedBox(height: GmSpace.s1),
                Text(progress.line, style: GmText.bodySm.copyWith(color: c.ink)),
                if (fraction != null) ...[
                  const SizedBox(height: GmSpace.s2),
                  InsightBarTrack(fraction: fraction, color: c.primary, track: c.surface),
                ],
              ],
            ),
          ),
        ],
      ),
    );
  }
}

class _EmptyCard extends StatelessWidget {
  const _EmptyCard();

  @override
  Widget build(BuildContext context) {
    final c = context.colors;
    return Container(
      margin: const EdgeInsets.only(bottom: GmSpace.s2),
      padding: const EdgeInsets.all(GmSpace.s4),
      decoration: BoxDecoration(color: c.surface, borderRadius: BorderRadius.circular(GmRadius.lg)),
      child: Text('기록이 쌓이면 내 몸의 반응을 알려 줄게요', style: GmText.cardTitle.copyWith(color: c.ink)),
    );
  }
}
