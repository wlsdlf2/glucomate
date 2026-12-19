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
import 'mission_progress_screen.dart';
import 'mission_widgets.dart';

/// 실험 제안 (디자인 Mission-Suggest): 오늘 제안을 하나씩 보여 주고 수락 · 다른 실험 · 쉬기
class MissionSuggestScreen extends ConsumerStatefulWidget {
  const MissionSuggestScreen({super.key});

  @override
  ConsumerState<MissionSuggestScreen> createState() => _MissionSuggestScreenState();
}

class _MissionSuggestScreenState extends ConsumerState<MissionSuggestScreen> {
  int _index = 0;
  bool _busy = false;

  Future<void> _accept(Mission mission) async {
    setState(() => _busy = true);
    try {
      final started = await ref.read(missionApiProvider).accept(mission.id);
      if (!mounted) return;
      refreshAfterMissionChange(ref);
      await Navigator.of(context)
          .pushReplacement(MaterialPageRoute<void>(builder: (_) => MissionProgressScreen(id: started.id)));
    } on ApiException catch (e) {
      if (!mounted) return;
      setState(() => _busy = false);
      showApiError(context, e);
    }
  }

  /// 오늘 제안을 모두 넘긴다 (다음 날 새 제안)
  Future<void> _rest(List<Mission> suggestions) async {
    setState(() => _busy = true);
    try {
      final api = ref.read(missionApiProvider);
      for (final m in suggestions) {
        await api.dismiss(m.id);
      }
      if (!mounted) return;
      Navigator.of(context).pop();
    } on ApiException catch (e) {
      if (!mounted) return;
      setState(() => _busy = false);
      showApiError(context, e);
    } finally {
      // 일부만 넘긴 채 실패해도 화면이 서버 상태를 따라가게
      refreshAfterMissionChange(ref);
    }
  }

  @override
  Widget build(BuildContext context) {
    final list = ref.watch(missionListProvider);
    final suggestions = [...?list.value?.where((m) => m.suggested)];
    final current = suggestions.isEmpty ? null : suggestions[_index % suggestions.length];
    return MissionScaffold(
      title: '실험 제안',
      body: missionAsync(
        list,
        () => ref.invalidate(missionListProvider),
        (_) => current == null
            ? Center(
                child: Text('오늘은 새 실험 제안이 없어요', style: GmText.body.copyWith(color: context.colors.ink)),
              )
            : _Suggestion(mission: current, today: dateOnly(ref.watch(clockProvider)())),
      ),
      buttons: current == null
          ? const []
          : [
              GmButton(label: '이번 주에 해볼게요', loading: _busy, onPressed: _busy ? null : () => _accept(current)),
              if (suggestions.length > 1)
                GmButton.secondary(label: '다른 실험 보기', onPressed: _busy ? null : () => setState(() => _index++)),
              TextButton(onPressed: _busy ? null : () => _rest(suggestions), child: const Text('이번 주는 쉴게요')),
            ],
    );
  }
}

class _Suggestion extends StatelessWidget {
  const _Suggestion({required this.mission, required this.today});

  final Mission mission;
  final DateTime today;

  @override
  Widget build(BuildContext context) {
    final c = context.colors;
    final baseline = mission.baselineLine;
    return ListView(
      children: [
        const SizedBox(height: GmSpace.s2),
        Text('이번 주 실험', style: GmText.label.copyWith(color: c.inkSoft)),
        const SizedBox(height: GmSpace.s2),
        Text(mission.reason, style: GmText.bodySm.copyWith(color: c.inkSoft)),
        const SizedBox(height: GmSpace.s2),
        Text(mission.title, style: GmText.title.copyWith(color: c.ink, fontSize: 24)),
        const SizedBox(height: GmSpace.s3),
        Wrap(
          spacing: GmSpace.s2,
          children: [
            // 서버 설정 reward.mission-day · reward.mission-result와 맞춘다 (docs/decisions.md)
            for (final t in ['하는 날마다 +3', '결과 보면 +10'])
              Chip(
                label: Text(t, style: GmText.label.copyWith(color: c.ink)),
              ),
          ],
        ),
        const SizedBox(height: GmSpace.s3),
        MissionCard(
          child: Column(
            children: [
              MissionInfoRow(label: '기간', value: mission.periodLine(today)),
              MissionInfoRow(label: '목표', value: mission.goalLine),
              if (baseline != null) MissionInfoRow(label: '비교 기준', value: baseline),
            ],
          ),
        ),
        const SizedBox(height: GmSpace.s3),
        Text(mission.howToLine, style: GmText.bodySm.copyWith(color: c.inkSoft)),
        const SizedBox(height: GmSpace.s4),
      ],
    );
  }
}
