import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';
import 'package:material_ui/material_ui.dart';

import '../../core/clock.dart';
import '../../core/theme/gm_colors.dart';
import '../../core/theme/gm_tokens.dart';
import '../../core/widgets/gm_button.dart';
import '../../core/widgets/mallang_room.dart';
import '../records/timeline.dart';
import '../records/timeline_api.dart';
import '../records/timeline_rows.dart';
import '../records/write_routes.dart';
import 'home_text.dart';

/// S05 홈(오늘 탭): 날짜, 말랑이 방, 오늘 할 일, 혈당 · 식사 적기.
/// 별사탕 · 방 꾸미기 · 약 · 실험은 그 기능이 생기는 단계에서 붙인다.
/// 앱으로 돌아올 때마다 지금 시각을 다시 읽고 기록을 새로 불러온다 (켜 둔 채 자정이 지나도 맞게)
class TodayScreen extends ConsumerStatefulWidget {
  const TodayScreen({super.key});

  @override
  ConsumerState<TodayScreen> createState() => _TodayScreenState();
}

class _TodayScreenState extends ConsumerState<TodayScreen> {
  late final AppLifecycleListener _lifecycle;

  @override
  void initState() {
    super.initState();
    _lifecycle = AppLifecycleListener(
      onResume: () {
        ref.invalidate(timelineProvider);
        setState(() {});
      },
    );
  }

  @override
  void dispose() {
    _lifecycle.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final c = context.colors;
    final now = ref.watch(clockProvider)();
    final today = dateOnly(now);
    final timeline = ref.watch(timelineProvider(today));
    final fasting = timeline.value?.fasting;
    return SafeArea(
      key: const Key('screen-today'),
      bottom: false,
      child: Padding(
        padding: const EdgeInsets.symmetric(horizontal: GmSpace.s5),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            Expanded(
              child: RefreshIndicator(
                onRefresh: () => ref.refresh(timelineProvider(today).future),
                child: ListView(
                  children: [
                    const SizedBox(height: GmSpace.s4),
                    Text(homeDateLabel(today), style: GmText.titleXl.copyWith(color: c.ink)),
                    const SizedBox(height: GmSpace.s4),
                    MallangRoom(
                      key: const Key('mallang-room'),
                      line: mallangLine(now, fastingDone: fasting != null),
                    ),
                    const SizedBox(height: GmSpace.s5),
                    Text('오늘 할 일', style: GmText.title.copyWith(color: c.ink)),
                    const SizedBox(height: GmSpace.s3),
                    _FastingTile(
                      fasting: fasting,
                      loading: timeline.isLoading && !timeline.hasValue,
                      failed: timeline.hasError && !timeline.hasValue,
                      onRetry: () => ref.invalidate(timelineProvider(today)),
                    ),
                    const SizedBox(height: GmSpace.s4),
                  ],
                ),
              ),
            ),
            Row(
              children: [
                Expanded(
                  child: GmButton(label: '혈당 적기', onPressed: () => context.push(WriteRoutes.glucose)),
                ),
                const SizedBox(width: GmSpace.s3),
                Expanded(
                  child: GmButton.secondary(label: '식사 적기', onPressed: () => context.push(WriteRoutes.meal)),
                ),
              ],
            ),
            const SizedBox(height: GmSpace.s3),
          ],
        ),
      ),
    );
  }
}

class _FastingTile extends ConsumerWidget {
  const _FastingTile({required this.fasting, required this.loading, required this.failed, required this.onRetry});

  final Fasting? fasting;
  final bool loading;
  final bool failed;
  final VoidCallback onRetry;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final c = context.colors;
    final done = fasting != null;
    final toLocal = ref.watch(localTimeProvider);
    final detail = switch (fasting) {
      final f? => '${formatTime(toLocal(f.measuredAt))} · ${f.valueMgDl}',
      null when failed => '불러오지 못했어요 · 눌러서 다시',
      null when loading => '불러오는 중',
      null => '일어나서 바로 재 봐요',
    };
    return Material(
      key: const Key('task-fasting'),
      color: done ? c.primaryTint : c.surface,
      borderRadius: BorderRadius.circular(GmRadius.md),
      child: InkWell(
        borderRadius: BorderRadius.circular(GmRadius.md),
        onTap: failed ? onRetry : (done ? null : () => context.push('${WriteRoutes.glucose}?context=FASTING')),
        child: Padding(
          padding: const EdgeInsets.all(GmSpace.s4),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Row(
                children: [
                  Expanded(
                    child: Text('공복 혈당', style: GmText.cardTitle.copyWith(color: c.ink)),
                  ),
                  if (done) Text('완료', style: GmText.label.copyWith(color: c.doneInk)),
                ],
              ),
              const SizedBox(height: GmSpace.s2),
              Text(detail, style: GmText.bodySm.copyWith(color: c.inkSoft)),
            ],
          ),
        ),
      ),
    );
  }
}
