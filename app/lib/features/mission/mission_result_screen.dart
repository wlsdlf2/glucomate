import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';

import '../../core/api/api_exception.dart';
import '../../core/theme/gm_colors.dart';
import '../../core/theme/gm_tokens.dart';
import '../../core/widgets/gm_button.dart';
import '../../core/widgets/show_error.dart';
import '../insight/insight_widgets.dart';
import 'mission.dart';
import 'mission_api.dart';
import 'mission_progress_screen.dart';
import 'mission_suggest_screen.dart';
import 'mission_widgets.dart';

/// 실험 결과 (디자인 Mission): 해낸 횟수, 평소와 이번 주 비교, 표본 적음 안내, 한 주 더 · 다음 실험.
/// 처음 보면 서버가 결과 보상을 주므로 지갑을 다시 불러온다
class MissionResultScreen extends ConsumerStatefulWidget {
  const MissionResultScreen({super.key, required this.id});

  final int id;

  @override
  ConsumerState<MissionResultScreen> createState() => _MissionResultScreenState();
}

class _MissionResultScreenState extends ConsumerState<MissionResultScreen> {
  bool _busy = false;

  Future<void> _retry() async {
    setState(() => _busy = true);
    try {
      final again = await ref.read(missionApiProvider).retry(widget.id);
      if (!mounted) return;
      refreshAfterMissionChange(ref);
      await Navigator.of(context)
          .pushReplacement(MaterialPageRoute<void>(builder: (_) => MissionProgressScreen(id: again.id)));
    } on ApiException catch (e) {
      if (!mounted) return;
      setState(() => _busy = false);
      showApiError(context, e);
    }
  }

  @override
  Widget build(BuildContext context) {
    ref.listen(missionResultProvider(widget.id), (previous, next) {
      if (next.hasValue && previous?.hasValue != true) refreshAfterMissionChange(ref);
    });
    final result = ref.watch(missionResultProvider(widget.id));
    final title = ref.watch(missionDetailProvider(widget.id)).value?.mission.title;
    return MissionScaffold(
      title: '실험 결과',
      body: missionAsync(
        result,
        () => ref.invalidate(missionResultProvider(widget.id)),
        (value) => _Result(result: value, title: title),
      ),
      buttons: result.hasValue
          ? [
              GmButton(label: '한 주 더 해보기', loading: _busy, onPressed: _busy ? null : _retry),
              GmButton.secondary(
                label: '다음 실험으로',
                onPressed: _busy
                    ? null
                    : () =>
                          Navigator.of(context)
                              .pushReplacement(MaterialPageRoute<void>(builder: (_) => const MissionSuggestScreen())),
              ),
            ]
          : const [],
    );
  }
}

class _Result extends StatelessWidget {
  const _Result({required this.result, required this.title});

  final MissionResult result;
  final String? title;

  @override
  Widget build(BuildContext context) {
    final c = context.colors;
    final small = GmText.label.copyWith(color: c.inkSoft, fontWeight: FontWeight.w400);
    final few = result.fewSamplesLine;
    return ListView(
      children: [
        const SizedBox(height: GmSpace.s2),
        Text(result.headline, style: GmText.titleXl.copyWith(color: c.ink)),
        if (title != null) ...[
          const SizedBox(height: GmSpace.s2),
          Text(title!, style: GmText.body.copyWith(color: c.inkSoft)),
        ],
        const SizedBox(height: GmSpace.s4),
        Text(result.message, style: GmText.title.copyWith(color: c.ink)),
        if (result.hasComparison) ...[
          const SizedBox(height: GmSpace.s3),
          Row(
            children: [
              Expanded(
                child: _Value(label: '평소', value: result.baselineValue, basis: result.baselineBasis),
              ),
              const SizedBox(width: GmSpace.s2),
              Expanded(
                child: _Value(label: '실험한 날', value: result.resultValue, basis: result.resultBasis),
              ),
            ],
          ),
        ],
        if (few != null) ...[
          const SizedBox(height: GmSpace.s3),
          Text(few, style: GmText.bodySm.copyWith(color: c.inkSoft)),
        ],
        const SizedBox(height: GmSpace.s3),
        Text(insightNotice, style: small),
        const SizedBox(height: GmSpace.s4),
      ],
    );
  }
}

class _Value extends StatelessWidget {
  const _Value({required this.label, required this.value, required this.basis});

  final String label;
  final String value;
  final String basis;

  @override
  Widget build(BuildContext context) {
    final c = context.colors;
    return MissionCard(
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text(label, style: GmText.label.copyWith(color: c.inkSoft)),
          const SizedBox(height: GmSpace.s1),
          Text(value, style: GmText.titleXl.copyWith(color: c.ink)),
          Text(
            basis,
            style: GmText.label.copyWith(color: c.inkSoft, fontWeight: FontWeight.w400),
          ),
        ],
      ),
    );
  }
}
