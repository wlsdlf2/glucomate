import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';

import '../../core/api/api_exception.dart';
import '../../core/theme/gm_colors.dart';
import '../../core/theme/gm_tokens.dart';
import 'insight.dart';
import 'insight_api.dart';
import 'insight_widgets.dart';

/// S10 인사이트 상세 (디자인 Insight): 한 줄 요약, 그룹별 막대, 기준 설명, 고지 문구.
/// '이걸로 실험해볼까요?'는 미션(Phase 4)이 생기면 붙인다
class InsightDetailScreen extends ConsumerWidget {
  const InsightDetailScreen({super.key, required this.id});

  final int id;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final c = context.colors;
    final detail = ref.watch(insightDetailProvider(id));
    return Scaffold(
      backgroundColor: c.bg,
      appBar: AppBar(
        backgroundColor: c.bg,
        title: Text(detail.value?.summary.title ?? '', style: GmText.title.copyWith(color: c.ink, fontSize: 20)),
      ),
      body: Padding(
        padding: const EdgeInsets.symmetric(horizontal: GmSpace.s5),
        child: switch (detail) {
          AsyncValue(:final value?) => _Body(detail: value),
          AsyncValue(error: ServerException(statusCode: 404)) => Center(
            child: Text(
              '기록이 바뀌어 이 인사이트가 사라졌어요.',
              textAlign: TextAlign.center,
              style: GmText.body.copyWith(color: c.ink),
            ),
          ),
          AsyncValue(:final error?) => InsightError(
            error: error,
            onRetry: () => ref.invalidate(insightDetailProvider(id)),
          ),
          _ => const Center(child: CircularProgressIndicator()),
        },
      ),
    );
  }
}

class _Body extends StatelessWidget {
  const _Body({required this.detail});

  final InsightDetail detail;

  @override
  Widget build(BuildContext context) {
    final c = context.colors;
    final bars = detail.bars;
    final extra = detail.extraLine;
    final small = GmText.label.copyWith(color: c.inkSoft, fontWeight: FontWeight.w400);
    return ListView(
      children: [
        const SizedBox(height: GmSpace.s2),
        Text(detail.summary.headline, style: GmText.title.copyWith(color: c.ink, fontSize: 24)),
        const SizedBox(height: GmSpace.s4),
        Text(detail.chartCaption, style: GmText.label.copyWith(color: c.inkSoft)),
        const SizedBox(height: GmSpace.s2),
        Container(
          padding: const EdgeInsets.symmetric(horizontal: GmSpace.s4, vertical: GmSpace.s1),
          decoration: BoxDecoration(color: c.surface, borderRadius: BorderRadius.circular(GmRadius.lg)),
          child: Column(
            children: [
              for (var i = 0; i < bars.length; i++)
                Container(
                  padding: const EdgeInsets.symmetric(vertical: GmSpace.s3),
                  decoration: i == bars.length - 1
                      ? null
                      : BoxDecoration(
                          border: Border(bottom: BorderSide(color: c.bg)),
                        ),
                  child: Column(
                    children: [
                      Row(
                        crossAxisAlignment: CrossAxisAlignment.baseline,
                        textBaseline: TextBaseline.alphabetic,
                        children: [
                          Text(bars[i].label, style: GmText.body.copyWith(color: c.ink)),
                          const SizedBox(width: GmSpace.s1),
                          Text('· ${bars[i].count}건', style: small),
                          const Spacer(),
                          Text(bars[i].valueLabel, style: GmText.title.copyWith(color: c.ink)),
                        ],
                      ),
                      const SizedBox(height: GmSpace.s2),
                      InsightBarTrack(
                        fraction: bars[i].fraction,
                        color: bars[i].highlighted ? c.primary : c.line,
                        track: c.primaryTint,
                        height: 12,
                      ),
                    ],
                  ),
                ),
            ],
          ),
        ),
        if (extra != null) ...[
          const SizedBox(height: GmSpace.s3),
          Text(extra, style: GmText.body.copyWith(color: c.ink)),
        ],
        const SizedBox(height: GmSpace.s3),
        Text(detail.basisLine, style: small),
        const SizedBox(height: GmSpace.s1),
        const InsightNotice(),
        const SizedBox(height: GmSpace.s5),
      ],
    );
  }
}
