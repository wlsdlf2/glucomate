import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';

import '../../core/theme/gm_colors.dart';
import '../../core/theme/gm_tokens.dart';
import '../../core/widgets/gm_choice_chip.dart';
import '../insight/insight_widgets.dart';
import 'dashboard.dart';
import 'dashboard_api.dart';
import 'fasting_chart.dart';

/// 대시보드 경로
const dashboardPath = '/dashboard';

/// S12 대시보드 (디자인 Dashboard): 주간 · 월간 공복 추이, 목표 범위 안 횟수, 복약
class DashboardScreen extends ConsumerStatefulWidget {
  const DashboardScreen({super.key});

  @override
  ConsumerState<DashboardScreen> createState() => _DashboardScreenState();
}

class _DashboardScreenState extends ConsumerState<DashboardScreen> {
  var _period = DashboardPeriod.week;

  @override
  Widget build(BuildContext context) {
    final c = context.colors;
    final summary = ref.watch(dashboardProvider(_period));
    final value = summary.value;
    return Scaffold(
      key: const Key('screen-dashboard'),
      backgroundColor: c.bg,
      appBar: AppBar(
        backgroundColor: c.bg,
        title: Text(_period.title, style: GmText.title.copyWith(color: c.ink)),
        actions: [
          if (value != null)
            Padding(
              padding: const EdgeInsets.only(right: GmSpace.s5),
              child: Text(
                '${shortDate(value.from)} – ${shortDate(value.to)}',
                style: GmText.bodySm.copyWith(color: c.inkSoft),
              ),
            ),
        ],
      ),
      body: Padding(
        padding: const EdgeInsets.symmetric(horizontal: GmSpace.s5),
        child: Column(
          children: [
            Row(
              children: [
                for (final period in DashboardPeriod.values) ...[
                  if (period != DashboardPeriod.values.first) const SizedBox(width: GmSpace.s2),
                  Expanded(
                    child: GmChoiceChip(
                      label: period.label,
                      selected: period == _period,
                      onTap: () => setState(() => _period = period),
                    ),
                  ),
                ],
              ],
            ),
            const SizedBox(height: GmSpace.s3),
            Expanded(
              child: summary.when(
                loading: () => const Center(child: CircularProgressIndicator()),
                error: (e, _) => InsightError(error: e, onRetry: () => ref.invalidate(dashboardProvider(_period))),
                data: (s) => _Body(key: ValueKey(_period), summary: s),
              ),
            ),
          ],
        ),
      ),
    );
  }
}

class _Body extends StatelessWidget {
  const _Body({super.key, required this.summary});

  final DashboardSummary summary;

  @override
  Widget build(BuildContext context) {
    final c = context.colors;
    final s = summary;
    return ListView(
      children: [
        Container(
          padding: const EdgeInsets.all(GmSpace.s4),
          decoration: BoxDecoration(color: c.surface, borderRadius: BorderRadius.circular(GmRadius.lg)),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: [
              Text('공복 혈당 · mg/dL', style: GmText.label.copyWith(color: c.inkSoft)),
              const SizedBox(height: GmSpace.s2),
              FastingChart(summary: s),
            ],
          ),
        ),
        const SizedBox(height: GmSpace.s2),
        Row(
          children: [
            _Tile(label: '공복 평균', value: s.fasting.average?.toString()),
            const SizedBox(width: GmSpace.s2),
            _Tile(label: '공복 범위 안', value: _ratio(s.fasting.inRange, s.fasting.count)),
          ],
        ),
        const SizedBox(height: GmSpace.s2),
        Row(
          children: [
            _Tile(
              label: s.postMeal.average == null ? '식후 범위 안' : '식후 범위 안 · 평균 ${s.postMeal.average}',
              value: _ratio(s.postMeal.inRange, s.postMeal.count),
            ),
            const SizedBox(width: GmSpace.s2),
            _Tile(label: '복약', value: _ratio(s.medicationTaken, s.medicationDue)),
          ],
        ),
        const SizedBox(height: GmSpace.s4),
        Text(s.line, style: GmText.body.copyWith(color: c.ink)),
        const SizedBox(height: GmSpace.s3),
        const InsightNotice(),
        const SizedBox(height: GmSpace.s5),
      ],
    );
  }

  static String? _ratio(int part, int total) => total == 0 ? null : '$part/$total';
}

class _Tile extends StatelessWidget {
  const _Tile({required this.label, required this.value});

  final String label;

  /// 기록이 없으면 null
  final String? value;

  @override
  Widget build(BuildContext context) {
    final c = context.colors;
    return Expanded(
      child: Container(
        padding: const EdgeInsets.all(GmSpace.s3),
        decoration: BoxDecoration(color: c.surface, borderRadius: BorderRadius.circular(GmRadius.md)),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Text(
              label,
              style: GmText.label.copyWith(color: c.inkSoft, fontWeight: FontWeight.w400),
            ),
            const SizedBox(height: GmSpace.s1),
            Text(value ?? '–', style: GmText.titleXl.copyWith(color: c.ink)),
          ],
        ),
      ),
    );
  }
}
