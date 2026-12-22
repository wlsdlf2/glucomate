import 'package:material_ui/material_ui.dart';

import '../../core/theme/gm_colors.dart';
import '../../core/theme/gm_tokens.dart';
import '../../core/widgets/gm_button.dart';
import '../user/user_profile.dart';
import 'onboarding_screen.dart';

/// 3/6 측정 빈도 · 생활 시간 (디자인 Ob5). 안 먹는 끼니는 '안 먹음'
class RoutineStep extends StatefulWidget {
  const RoutineStep({
    super.key,
    required this.profile,
    required this.busy,
    required this.onSubmit,
    this.submitLabel = '다음',
  });

  final UserProfile profile;
  final bool busy;
  final Future<void> Function(Map<String, dynamic> change) onSubmit;

  /// 온보딩은 '다음', 마이에서 고칠 때는 '저장'
  final String submitLabel;

  @override
  State<RoutineStep> createState() => _RoutineStepState();
}

class _RoutineStepState extends State<RoutineStep> {
  /// 다시 먹는 끼니로 돌릴 때 쓰는 시각
  static const _defaultMeals = {'BREAKFAST': '08:00', 'LUNCH': '12:30', 'DINNER': '19:00'};

  late String _frequency = widget.profile.measureFrequency;
  late String? _primary = widget.profile.primaryMeasure;
  late String _fasting = widget.profile.fastingTime;
  late final Map<String, String?> _meals = Map.of(widget.profile.meals);

  void _submit() {
    widget.onSubmit({
      'measureFrequency': _frequency,
      if (_frequency == 'LESS_THAN_DAILY' && _primary != null) 'primaryMeasure': _primary,
      'fastingTime': _fasting,
      for (final MapEntry(:key, :value) in _meals.entries) '${key.toLowerCase()}Time': ?value,
      'skippedMeals': [
        for (final MapEntry(:key, :value) in _meals.entries)
          if (value == null) key,
      ],
    });
  }

  Future<String?> _pick(String current) async {
    final parts = current.split(':');
    final picked = await showTimePicker(
      context: context,
      initialTime: TimeOfDay(hour: int.parse(parts[0]), minute: int.parse(parts[1])),
    );
    if (picked == null) return null;
    String two(int n) => n.toString().padLeft(2, '0');
    return '${two(picked.hour)}:${two(picked.minute)}';
  }

  @override
  Widget build(BuildContext context) {
    final c = context.colors;
    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        Expanded(
          child: ListView(
            children: [
              const SizedBox(height: GmSpace.s4),
              Text('평소처럼만 하면 돼요', style: GmText.titleXl.copyWith(color: c.ink)),
              const SizedBox(height: GmSpace.s2),
              Text('의료진이 권한 것보다 더 자주 재라고 하지 않아요.', style: GmText.bodySm.copyWith(color: c.inkSoft)),
              const SizedBox(height: GmSpace.s5),
              Text('평소 혈당은 얼마나 재세요?', style: GmText.label.copyWith(color: c.inkSoft)),
              const SizedBox(height: GmSpace.s2),
              ChoiceChips(
                keyPrefix: 'frequency',
                labels: measureFrequencyLabels,
                selected: _frequency,
                onSelect: (frequency) => setState(() => _frequency = frequency),
              ),
              if (_frequency == 'LESS_THAN_DAILY') ...[
                const SizedBox(height: GmSpace.s4),
                Text('주로 언제 재세요? (선택)', style: GmText.label.copyWith(color: c.inkSoft)),
                const SizedBox(height: GmSpace.s2),
                ChoiceChips(
                  keyPrefix: 'primary',
                  labels: const {'FASTING': '아침 공복', 'POST_MEAL': '식후'},
                  selected: _primary,
                  onSelect: (primary) => setState(() => _primary = primary == _primary ? null : primary),
                ),
              ],
              const SizedBox(height: GmSpace.s5),
              Text('보통 이 시간에', style: GmText.label.copyWith(color: c.inkSoft)),
              const SizedBox(height: GmSpace.s2),
              _TimeRow(
                key: const Key('time-FASTING'),
                title: '아침 공복 측정',
                time: _fasting,
                onTap: () async {
                  final time = await _pick(_fasting);
                  if (time != null) setState(() => _fasting = time);
                },
              ),
              for (final meal in UserProfile.mealTypes)
                _TimeRow(
                  key: Key('time-$meal'),
                  title: mealLabels[meal]!,
                  time: _meals[meal],
                  onTap: _meals[meal] == null
                      ? null
                      : () async {
                          final time = await _pick(_meals[meal]!);
                          if (time != null) setState(() => _meals[meal] = time);
                        },
                  skipKey: Key('skip-$meal'),
                  onToggleSkip: () => setState(() => _meals[meal] = _meals[meal] == null ? _defaultMeals[meal] : null),
                ),
              const SizedBox(height: GmSpace.s3),
              Text('안 먹는 끼니는 눌러서 ‘안 먹음’으로. 마이에서 언제든 바꿀 수 있어요.', style: GmText.bodySm.copyWith(color: c.inkSoft)),
            ],
          ),
        ),
        GmButton(
          key: const Key('onboarding-next'),
          label: widget.submitLabel,
          loading: widget.busy,
          onPressed: widget.busy ? null : _submit,
        ),
        const SizedBox(height: GmSpace.s4),
      ],
    );
  }
}

class _TimeRow extends StatelessWidget {
  const _TimeRow({super.key, required this.title, required this.time, this.onTap, this.skipKey, this.onToggleSkip});

  final String title;

  /// null = 안 먹음
  final String? time;
  final VoidCallback? onTap;
  final Key? skipKey;
  final VoidCallback? onToggleSkip;

  @override
  Widget build(BuildContext context) {
    final c = context.colors;
    return Padding(
      padding: const EdgeInsets.only(bottom: GmSpace.s2),
      child: Material(
        color: c.surface,
        borderRadius: BorderRadius.circular(GmRadius.md),
        child: InkWell(
          borderRadius: BorderRadius.circular(GmRadius.md),
          onTap: onTap,
          child: Padding(
            padding: const EdgeInsets.symmetric(horizontal: GmSpace.s4, vertical: GmSpace.s3),
            child: Row(
              children: [
                Expanded(
                  child: Text(title, style: GmText.bodyStrong.copyWith(color: c.ink)),
                ),
                Text(time ?? '안 먹음', style: GmText.body.copyWith(color: time == null ? c.inkSoft : c.ink)),
                if (onToggleSkip != null)
                  IconButton(
                    key: skipKey,
                    tooltip: time == null ? '먹는 끼니로' : '안 먹는 끼니로',
                    onPressed: onToggleSkip,
                    icon: Icon(time == null ? Icons.undo : Icons.block, color: c.inkSoft, size: 20),
                  ),
              ],
            ),
          ),
        ),
      ),
    );
  }
}
