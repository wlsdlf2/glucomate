import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';

import '../../core/api/api_exception.dart';
import '../../core/clock.dart';
import '../../core/theme/gm_colors.dart';
import '../../core/theme/gm_tokens.dart';
import '../../core/widgets/gm_button.dart';
import '../../core/widgets/show_error.dart';
import 'mission.dart';
import 'mission_api.dart';
import 'mission_result_screen.dart';
import 'mission_widgets.dart';

/// 실험 진행 (디자인 Mission-Progress): 며칠째 · 횟수, 요일별 수행, 실험한 식사, 그만두기.
/// 디자인의 '실험한 날 받은 별사탕 +6'은 하루 상한 때문에 실험별로 정확히 셀 수 없어 뺀다
class MissionProgressScreen extends ConsumerStatefulWidget {
  const MissionProgressScreen({super.key, required this.id});

  final int id;

  @override
  ConsumerState<MissionProgressScreen> createState() => _MissionProgressScreenState();
}

class _MissionProgressScreenState extends ConsumerState<MissionProgressScreen> {
  bool _busy = false;

  Future<void> _stop() async {
    final ok = await showDialog<bool>(
      context: context,
      builder: (context) => AlertDialog(
        title: const Text('이번 실험을 그만둘까요?'),
        content: const Text('지금까지 받은 별사탕은 그대로예요.'),
        actions: [
          TextButton(onPressed: () => Navigator.of(context).pop(false), child: const Text('계속하기')),
          TextButton(onPressed: () => Navigator.of(context).pop(true), child: const Text('그만두기')),
        ],
      ),
    );
    if (ok != true || !mounted) return;
    setState(() => _busy = true);
    try {
      await ref.read(missionApiProvider).dismiss(widget.id);
      if (!mounted) return;
      refreshAfterMissionChange(ref);
      Navigator.of(context).pop();
    } on ApiException catch (e) {
      if (!mounted) return;
      setState(() => _busy = false);
      showApiError(context, e);
    }
  }

  @override
  Widget build(BuildContext context) {
    final detail = ref.watch(missionDetailProvider(widget.id));
    final mission = detail.value?.mission;
    return MissionScaffold(
      title: '실험 진행',
      body: missionAsync(
        detail,
        () => ref.invalidate(missionDetailProvider(widget.id)),
        (value) => RefreshIndicator(
          onRefresh: () => ref.refresh(missionDetailProvider(widget.id).future),
          child: _Progress(detail: value, today: dateOnly(ref.watch(clockProvider)())),
        ),
      ),
      buttons: [
        if (mission != null && mission.ended)
          GmButton(
            label: '결과 보기',
            onPressed: () =>
                Navigator.of(context)
                    .pushReplacement(MaterialPageRoute<void>(builder: (_) => MissionResultScreen(id: widget.id))),
          ),
        if (mission != null && mission.inProgress)
          TextButton(onPressed: _busy ? null : _stop, child: const Text('실험 그만두기')),
      ],
    );
  }
}

class _Progress extends StatelessWidget {
  const _Progress({required this.detail, required this.today});

  final MissionDetail detail;
  final DateTime today;

  @override
  Widget build(BuildContext context) {
    final c = context.colors;
    final mission = detail.mission;
    final small = GmText.label.copyWith(color: c.inkSoft, fontWeight: FontWeight.w400);
    return ListView(
      children: [
        const SizedBox(height: GmSpace.s2),
        Text(mission.dayLine, style: GmText.label.copyWith(color: c.inkSoft)),
        const SizedBox(height: GmSpace.s2),
        Text(mission.progressLine, style: GmText.titleXl.copyWith(color: c.ink)),
        const SizedBox(height: GmSpace.s2),
        Text(mission.title, style: GmText.body.copyWith(color: c.ink)),
        const SizedBox(height: GmSpace.s4),
        Text('이번 주', style: GmText.cardTitle.copyWith(color: c.ink)),
        const SizedBox(height: GmSpace.s2),
        MissionCard(
          child: Row(
            children: [
              for (final day in detail.days)
                Expanded(
                  child: Column(
                    children: [
                      Text(weekdayLabel(day.date), style: GmText.bodySm.copyWith(color: c.ink)),
                      const SizedBox(height: GmSpace.s1),
                      Icon(
                        day.performed ? Icons.check_circle : Icons.circle_outlined,
                        color: day.performed ? c.primary : c.line,
                      ),
                      const SizedBox(height: GmSpace.s1),
                      Text(day.performed ? '했어요' : (day.date == today ? '오늘' : ''), style: small),
                    ],
                  ),
                ),
            ],
          ),
        ),
        if (mission.linksMeal && detail.meals.isNotEmpty) ...[
          const SizedBox(height: GmSpace.s4),
          Text(detail.mealsTitle, style: GmText.cardTitle.copyWith(color: c.ink)),
          const SizedBox(height: GmSpace.s2),
          MissionCard(
            child: Column(
              children: [
                for (final meal in detail.meals)
                  Padding(
                    padding: const EdgeInsets.symmetric(vertical: GmSpace.s2),
                    child: Row(
                      children: [
                        Expanded(
                          child: Column(
                            crossAxisAlignment: CrossAxisAlignment.start,
                            children: [
                              Text(meal.dateLabel, style: small),
                              Text(meal.menuLabel, style: GmText.body.copyWith(color: c.ink)),
                            ],
                          ),
                        ),
                        if (meal.riseLabel != null) Text(meal.riseLabel!, style: GmText.title.copyWith(color: c.ink)),
                      ],
                    ),
                  ),
              ],
            ),
          ),
        ],
        if (mission.inProgress) ...[
          const SizedBox(height: GmSpace.s3),
          Text(mission.remainingLine, style: GmText.bodySm.copyWith(color: c.inkSoft)),
        ],
        const SizedBox(height: GmSpace.s4),
      ],
    );
  }
}
