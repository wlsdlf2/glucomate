import 'dart:async';

import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';
import 'package:material_ui/material_ui.dart';

import '../../core/api/api_exception.dart';
import '../../core/clock.dart';
import '../../core/router/app_router.dart';
import '../../core/theme/gm_colors.dart';
import '../../core/theme/gm_tokens.dart';
import '../../core/widgets/gm_button.dart';
import '../../core/widgets/gm_choice_chip.dart';
import '../../core/widgets/mallang_room.dart';
import '../../core/widgets/show_error.dart';
import '../comeback/comeback.dart';
import '../comeback/comeback_api.dart';
import '../comeback/comeback_screen.dart';
import '../insight/insight.dart';
import '../insight/insight_api.dart';
import '../medication/medication.dart';
import '../medication/medication_api.dart';
import '../mission/mission.dart';
import '../mission/mission_api.dart';
import '../mission/mission_progress_screen.dart';
import '../mission/mission_result_screen.dart';
import '../mission/mission_suggest_screen.dart';
import '../outbox/outbox_providers.dart';
import '../outbox/unsent_screen.dart';
import '../records/timeline.dart';
import '../records/timeline_api.dart';
import '../records/timeline_rows.dart';
import '../records/write_routes.dart';
import '../reward/star_balance.dart';
import '../reward/wallet_api.dart';
import '../shop/room_screen.dart';
import '../shop/shop_api.dart';
import 'home_text.dart';

/// S05 홈(오늘 탭): 날짜, 말랑이 방, 오늘 할 일, 혈당 · 식사 적기.
/// 방 꾸미기 · 약 · 실험은 그 기능이 생기는 단계에서 붙인다.
/// 앱으로 돌아올 때마다 지금 시각을 다시 읽고 기록을 새로 불러온다 (켜 둔 채 자정이 지나도 맞게)
class TodayScreen extends ConsumerStatefulWidget {
  const TodayScreen({super.key});

  @override
  ConsumerState<TodayScreen> createState() => _TodayScreenState();
}

class _TodayScreenState extends ConsumerState<TodayScreen> {
  late final AppLifecycleListener _lifecycle;
  bool _welcoming = false;

  @override
  void initState() {
    super.initState();
    _lifecycle = AppLifecycleListener(
      onResume: () {
        ref.invalidate(timelineProvider);
        ref.invalidate(insightProgressProvider);
        ref.invalidate(missionListProvider);
        ref.invalidate(medicationDayProvider);
        ref.invalidate(walletProvider);
        ref.invalidate(roomProvider);
        ref.invalidate(comebackProvider);
        setState(() {});
      },
    );
  }

  /// 오래 쉬고 돌아왔으면 홈 위에 복귀 환영을 한 번 연다
  Future<void> _welcomeBack(Comeback? comeback) async {
    if (comeback == null || !comeback.due || _welcoming) return;
    _welcoming = true;
    await context.push<void>(comebackPath, extra: comeback.lastRecordedOn);
    _welcoming = false;
  }

  @override
  void dispose() {
    _lifecycle.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    ref.listen(comebackProvider, (_, next) {
      if (next is AsyncData<Comeback>) unawaited(_welcomeBack(next.value));
    });
    final c = context.colors;
    final now = ref.watch(clockProvider)();
    final today = dateOnly(now);
    final timeline = ref.watch(timelineProvider(today));
    final fasting = timeline.value?.fasting;
    final nextInsight = nearestProgress(ref.watch(insightProgressProvider).value ?? const []);
    final medications = ref.watch(medicationDayProvider).value;
    final mission = homeMission(ref.watch(missionListProvider).value ?? const []);
    final balance = ref.watch(walletProvider).value?.balance;
    final placements = ref.watch(roomProvider).value?.placedAssets ?? const <String, String>{};
    ref.watch(outboxItemsProvider);
    final hasStale = ref.watch(outboxSenderProvider).items.any((i) => i.isStale(now.toUtc()));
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
                onRefresh: () {
                  ref.invalidate(insightProgressProvider);
                  ref.invalidate(missionListProvider);
                  ref.invalidate(medicationDayProvider);
                  ref.invalidate(walletProvider);
                  return ref.refresh(timelineProvider(today).future);
                },
                child: ListView(
                  children: [
                    const SizedBox(height: GmSpace.s4),
                    Row(
                      children: [
                        Expanded(
                          child: Text(homeDateLabel(today), style: GmText.titleXl.copyWith(color: c.ink)),
                        ),
                        // 못 불러오면 숨긴다 (잔액은 다음에 다시 불러올 때 보임)
                        if (balance != null) StarBalance(balance: balance),
                      ],
                    ),
                    const SizedBox(height: GmSpace.s4),
                    if (hasStale) ...[
                      UnsentBanner(text: '30일 넘게 보내지 못한 기록이 있어요', onTap: () => context.push(unsentPath)),
                      const SizedBox(height: GmSpace.s3),
                    ],
                    MallangRoom(
                      key: const Key('mallang-room'),
                      line: mallangLine(now, fastingDone: fasting != null),
                      placements: placements,
                    ),
                    // 방 안에 두면 오른쪽 바닥 소품을 가려서 방 아래에 둔다
                    const SizedBox(height: GmSpace.s2),
                    Align(
                      alignment: Alignment.centerRight,
                      child: _RoomButton(onPressed: () => context.push(roomPath)),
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
                    if (medications != null)
                      for (final item in medications.items) ...[
                        const SizedBox(height: GmSpace.s2),
                        _MedicationTile(item: item, date: medications.date),
                      ],
                    if (mission != null) ...[const SizedBox(height: GmSpace.s2), _MissionCard(mission: mission)],
                    if (nextInsight != null) ...[
                      const SizedBox(height: GmSpace.s2),
                      _InsightProgressTile(progress: nextInsight),
                    ],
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

/// 오늘 복약 시점 하나 (디자인 Main '아침 약'): 먹었어요 · 못 먹었어요. 약 이름 대신 시점만 보인다
class _MedicationTile extends ConsumerStatefulWidget {
  const _MedicationTile({required this.item, required this.date});

  final MedicationDayItem item;
  final DateTime date;

  @override
  ConsumerState<_MedicationTile> createState() => _MedicationTileState();
}

class _MedicationTileState extends ConsumerState<_MedicationTile> {
  bool _busy = false;

  Future<void> _check(String status) async {
    setState(() => _busy = true);
    try {
      await ref.read(medicationApiProvider).check(widget.item.scheduleId, widget.date, status, 'HOME');
      ref
        ..invalidate(medicationDayProvider)
        ..invalidate(walletProvider);
    } on ApiException catch (e) {
      if (mounted) showApiError(context, e);
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final c = context.colors;
    final item = widget.item;
    return Container(
      key: Key('medication-${item.scheduleId}'),
      padding: const EdgeInsets.all(GmSpace.s4),
      decoration: BoxDecoration(color: c.surface, borderRadius: BorderRadius.circular(GmRadius.md)),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text(item.title, style: GmText.cardTitle.copyWith(color: c.ink)),
          const SizedBox(height: GmSpace.s1),
          Text(item.statusLine(ref.watch(localTimeProvider)), style: GmText.bodySm.copyWith(color: c.inkSoft)),
          const SizedBox(height: GmSpace.s2),
          Row(
            children: [
              for (final (status, label) in const [('TAKEN', '먹었어요'), ('MISSED', '못 먹었어요')]) ...[
                GmChoiceChip(
                  label: label,
                  selected: item.status == status,
                  onTap: () {
                    if (!_busy && item.status != status) _check(status);
                  },
                ),
                const SizedBox(width: GmSpace.s2),
              ],
            ],
          ),
        ],
      ),
    );
  }
}

/// 홈 실험 카드 (디자인 Main '이번 주 실험'): 결과 안내 → 진행 중 → 오늘 제안
class _MissionCard extends StatelessWidget {
  const _MissionCard({required this.mission});

  final Mission mission;

  Widget get _screen => mission.ended
      ? MissionResultScreen(id: mission.id)
      : mission.inProgress
      ? MissionProgressScreen(id: mission.id)
      : const MissionSuggestScreen();

  @override
  Widget build(BuildContext context) {
    final c = context.colors;
    final label = mission.ended
        ? '실험 결과가 나왔어요'
        : mission.inProgress
        ? '이번 주 실험'
        : '이번 주 실험 제안';
    return Material(
      key: const Key('mission-card'),
      color: c.primaryTint,
      borderRadius: BorderRadius.circular(GmRadius.lg),
      child: InkWell(
        borderRadius: BorderRadius.circular(GmRadius.lg),
        // 탭 바 위로 연다 (실험 화면끼리는 서로 바꿔 연다)
        onTap: () => Navigator.of(context, rootNavigator: true).push(MaterialPageRoute<void>(builder: (_) => _screen)),
        child: Padding(
          padding: const EdgeInsets.all(GmSpace.s4),
          child: Row(
            children: [
              if (mission.inProgress) ...[
                Column(
                  children: [
                    Text('${mission.dayNumber ?? 1}/${mission.periodDays}', style: GmText.title.copyWith(color: c.ink)),
                    Text('일째', style: GmText.label.copyWith(color: c.inkSoft)),
                  ],
                ),
                const SizedBox(width: GmSpace.s4),
              ],
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text(label, style: GmText.label.copyWith(color: c.inkSoft)),
                    const SizedBox(height: GmSpace.s1),
                    Text(mission.title, style: GmText.cardTitle.copyWith(color: c.ink)),
                  ],
                ),
              ),
            ],
          ),
        ),
      ),
    );
  }
}

/// 열리기 가장 가까운 인사이트까지 남은 기록 수. 누르면 인사이트 탭으로
class _InsightProgressTile extends StatelessWidget {
  const _InsightProgressTile({required this.progress});

  final InsightProgress progress;

  @override
  Widget build(BuildContext context) {
    final c = context.colors;
    return Material(
      key: const Key('insight-progress'),
      color: c.surface,
      borderRadius: BorderRadius.circular(GmRadius.md),
      child: InkWell(
        borderRadius: BorderRadius.circular(GmRadius.md),
        onTap: () => context.go(Routes.insight),
        child: Padding(
          padding: const EdgeInsets.all(GmSpace.s4),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Text('다음 인사이트', style: GmText.cardTitle.copyWith(color: c.ink)),
              const SizedBox(height: GmSpace.s2),
              Text(progress.homeLine, style: GmText.bodySm.copyWith(color: c.inkSoft)),
            ],
          ),
        ),
      ),
    );
  }
}

/// 방 아래 오른쪽의 '방 꾸미기' (작은 알약 버튼, 터치 영역 44)
class _RoomButton extends StatelessWidget {
  const _RoomButton({required this.onPressed});

  final VoidCallback onPressed;

  @override
  Widget build(BuildContext context) {
    final c = context.colors;
    return Material(
      color: c.surface,
      shape: const StadiumBorder(),
      child: InkWell(
        customBorder: const StadiumBorder(),
        onTap: onPressed,
        child: ConstrainedBox(
          constraints: const BoxConstraints(minHeight: GmSize.minTouch),
          child: Padding(
            padding: const EdgeInsets.symmetric(horizontal: GmSpace.s4),
            child: Center(
              widthFactor: 1,
              child: Text('방 꾸미기', style: GmText.bodyStrong.copyWith(color: c.ink)),
            ),
          ),
        ),
      ),
    );
  }
}
