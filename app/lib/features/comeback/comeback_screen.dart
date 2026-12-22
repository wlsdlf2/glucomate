import 'dart:async';

import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';
import 'package:material_ui/material_ui.dart';

import '../../core/api/api_exception.dart';
import '../../core/clock.dart';
import '../../core/theme/gm_colors.dart';
import '../../core/theme/gm_tokens.dart';
import '../../core/widgets/gm_button.dart';
import '../../core/widgets/mallang.dart';
import '../../core/widgets/show_error.dart';
import '../medication/medication_api.dart';
import '../mission/mission_api.dart';
import '../notification/notification_api.dart';
import '../notification/notification_settings_screen.dart';
import 'comeback.dart';
import 'comeback_api.dart';

/// 복귀 환영 경로
const comebackPath = '/comeback';

/// S14 복귀 환영 (디자인 Comeback): 오래 쉬고 돌아왔을 때 공백마다 한 번
class ComebackScreen extends ConsumerStatefulWidget {
  const ComebackScreen({super.key, this.lastRecordedOn});

  final DateTime? lastRecordedOn;

  @override
  ConsumerState<ComebackScreen> createState() => _ComebackScreenState();
}

class _ComebackScreenState extends ConsumerState<ComebackScreen> {
  var _goal = ComebackGoal.threeTimes;
  bool _busy = false;

  @override
  void initState() {
    super.initState();
    // 실패하면 다음에 한 번 더 보일 뿐
    unawaited(ref.read(comebackApiProvider).checked().catchError((Object _) {}));
  }

  Future<void> _start() async {
    setState(() => _busy = true);
    try {
      for (final type in _goal.alarmsOff) {
        await ref.read(notificationApiProvider).change(type, false);
      }
      if (mounted) Navigator.of(context).pop();
    } on ApiException catch (e) {
      if (mounted) showApiError(context, e);
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final c = context.colors;
    final today = ref.watch(clockProvider)();
    final last = widget.lastRecordedOn;
    final hasMedication = ref.watch(medicationSchedulesProvider).value?.isNotEmpty ?? false;
    final endedMission = ref.watch(missionListProvider).value?.any((m) => m.ended && !m.resultChecked) ?? false;
    return Scaffold(
      key: const Key('screen-comeback'),
      backgroundColor: c.bg,
      body: SafeArea(
        child: Padding(
          padding: const EdgeInsets.symmetric(horizontal: GmSpace.s5),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: [
              Expanded(
                child: ListView(
                  children: [
                    const SizedBox(height: GmSpace.s4),
                    Row(
                      children: [
                        Expanded(
                          child: Text('${today.month}월 ${today.day}일', style: GmText.titleXl.copyWith(color: c.ink)),
                        ),
                        if (last != null)
                          Text('마지막 기록 ${last.month}월 ${last.day}일', style: GmText.bodySm.copyWith(color: c.inkSoft)),
                      ],
                    ),
                    const SizedBox(height: GmSpace.s4),
                    const _Welcome(),
                    const SizedBox(height: GmSpace.s4),
                    Text('오늘 한 끼만 적어볼까요?', style: GmText.title.copyWith(color: c.ink)),
                    const SizedBox(height: GmSpace.s2),
                    Text('쉬는 동안의 기록은 비어 있어도 괜찮아요. 모아둔 별사탕과 방은 그대로예요.', style: GmText.body.copyWith(color: c.inkSoft)),
                    const SizedBox(height: GmSpace.s4),
                    Text('이번 주 목표를 가볍게', style: GmText.label.copyWith(color: c.inkSoft)),
                    const SizedBox(height: GmSpace.s2),
                    for (final goal in ComebackGoal.values)
                      if (goal != ComebackGoal.medicationOnly || hasMedication) ...[
                        _GoalRow(goal: goal, selected: goal == _goal, onTap: () => setState(() => _goal = goal)),
                        const SizedBox(height: GmSpace.s2),
                      ],
                    if (_goal.alarmsOff.isNotEmpty) ...[
                      Text(
                        '이 목표에 없는 측정 · 식사 알림은 꺼 둘게요. 알림 설정에서 언제든 다시 켤 수 있어요.',
                        style: GmText.bodySm.copyWith(color: c.inkSoft),
                      ),
                      const SizedBox(height: GmSpace.s2),
                    ],
                    Text(
                      endedMission ? '진행 중이던 실험은 끝난 것으로 정리했어요. 기록이 쌓이면 새 실험을 제안해요.' : '기록이 쌓이면 새 실험을 제안해요.',
                      style: GmText.bodySm.copyWith(color: c.inkSoft),
                    ),
                    const SizedBox(height: GmSpace.s4),
                  ],
                ),
              ),
              GmButton(key: const Key('comeback-start'), label: '이걸로 다시 시작', onPressed: _busy ? null : _start),
              TextButton(
                onPressed: () => context.push(notificationSettingsPath),
                child: Text(
                  '알림 다시 설정하기',
                  style: GmText.body.copyWith(color: c.inkSoft, decoration: TextDecoration.underline),
                ),
              ),
              const SizedBox(height: GmSpace.s2),
            ],
          ),
        ),
      ),
    );
  }
}

/// 러그 위에서 활짝 웃는 말랑이와 말풍선
class _Welcome extends StatelessWidget {
  const _Welcome();

  @override
  Widget build(BuildContext context) {
    final c = context.colors;
    return ClipRRect(
      borderRadius: BorderRadius.circular(GmRadius.xl),
      child: SizedBox(
        height: 200,
        child: Stack(
          alignment: Alignment.bottomCenter,
          children: [
            Positioned.fill(child: ColoredBox(color: c.roomWall)),
            Positioned(left: 0, right: 0, bottom: 0, height: 100, child: ColoredBox(color: c.roomFloor)),
            Positioned(
              bottom: 20,
              child: Container(
                width: 240,
                height: 52,
                decoration: BoxDecoration(
                  color: c.star,
                  borderRadius: const BorderRadius.all(Radius.elliptical(120, 26)),
                ),
              ),
            ),
            const Positioned(bottom: 32, child: Mallang(width: 142, happy: true)),
            Positioned(
              right: GmSpace.s3,
              top: GmSpace.s3,
              child: Container(
                padding: const EdgeInsets.symmetric(horizontal: GmSpace.s3, vertical: GmSpace.s2),
                decoration: BoxDecoration(color: c.surface, borderRadius: BorderRadius.circular(GmRadius.md)),
                child: Text('다시 와줘서 반가워!', style: GmText.bodySm.copyWith(color: c.ink)),
              ),
            ),
          ],
        ),
      ),
    );
  }
}

class _GoalRow extends StatelessWidget {
  const _GoalRow({required this.goal, required this.selected, required this.onTap});

  final ComebackGoal goal;
  final bool selected;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    final c = context.colors;
    return Semantics(
      selected: selected,
      button: true,
      child: Material(
        color: c.surface,
        shape: RoundedRectangleBorder(
          borderRadius: BorderRadius.circular(GmRadius.md),
          side: BorderSide(color: selected ? c.ink : Colors.transparent, width: 2),
        ),
        child: InkWell(
          key: Key('comeback-${goal.name}'),
          borderRadius: BorderRadius.circular(GmRadius.md),
          onTap: onTap,
          child: ConstrainedBox(
            constraints: const BoxConstraints(minHeight: 52),
            child: Padding(
              padding: const EdgeInsets.symmetric(horizontal: GmSpace.s4, vertical: GmSpace.s2),
              child: Row(
                children: [
                  Expanded(
                    child: Text(goal.label, style: GmText.bodyStrong.copyWith(color: c.ink)),
                  ),
                  Text(goal.detail, style: GmText.bodySm.copyWith(color: c.inkSoft)),
                ],
              ),
            ),
          ),
        ),
      ),
    );
  }
}
