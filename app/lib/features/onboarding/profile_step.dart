import 'package:flutter/services.dart';
import 'package:material_ui/material_ui.dart';

import '../../core/theme/gm_colors.dart';
import '../../core/theme/gm_tokens.dart';
import '../../core/widgets/gm_button.dart';
import '../user/user_profile.dart';
import 'onboarding_screen.dart';

/// 2/6 기본 정보 (디자인 Ob4): 당뇨 유형(선택) · 목표 범위
class ProfileStep extends StatefulWidget {
  const ProfileStep({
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
  State<ProfileStep> createState() => _ProfileStepState();
}

class _ProfileStepState extends State<ProfileStep> {
  late String? _type = widget.profile.diabetesType;
  late final _fastingMin = TextEditingController(text: '${widget.profile.fastingMin}');
  late final _fastingMax = TextEditingController(text: '${widget.profile.fastingMax}');
  late final _postMealMax = TextEditingController(text: '${widget.profile.postMealMax}');

  @override
  void dispose() {
    _fastingMin.dispose();
    _fastingMax.dispose();
    _postMealMax.dispose();
    super.dispose();
  }

  /// 저장하지 못하는 목표 범위 (빈칸 · 최소가 최대보다 작지 않음)
  bool _invalidRange = false;

  void _submit() {
    final fastingMin = int.tryParse(_fastingMin.text);
    final fastingMax = int.tryParse(_fastingMax.text);
    final postMealMin = widget.profile.postMealMin;
    final postMealMax = int.tryParse(_postMealMax.text);
    final valid =
        fastingMin != null &&
        fastingMax != null &&
        postMealMax != null &&
        fastingMin < fastingMax &&
        (postMealMin == null || postMealMin < postMealMax);
    setState(() => _invalidRange = !valid);
    if (!valid) return;
    widget.onSubmit({
      if (_type != null) 'diabetesType': _type,
      'fastingTarget': {'min': fastingMin, 'max': fastingMax},
      'postMealTarget': {'min': postMealMin, 'max': postMealMax},
    });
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
              Text('나에 대해 조금만\n알려주세요', style: GmText.titleXl.copyWith(color: c.ink)),
              const SizedBox(height: GmSpace.s5),
              Text('해당하는 것 (선택)', style: GmText.label.copyWith(color: c.inkSoft)),
              const SizedBox(height: GmSpace.s2),
              ChoiceChips(
                keyPrefix: 'diabetes',
                labels: diabetesTypeLabels,
                selected: _type,
                onSelect: (type) => setState(() => _type = type == _type ? null : type),
              ),
              const SizedBox(height: GmSpace.s5),
              Text('목표 혈당 범위 (mg/dL)', style: GmText.label.copyWith(color: c.inkSoft)),
              const SizedBox(height: GmSpace.s2),
              _RangeRow(title: '공복', detail: '아침 첫 측정', min: _fastingMin, max: _fastingMax, keyPrefix: 'fasting'),
              const SizedBox(height: GmSpace.s2),
              _RangeRow(title: '식후 2시간', detail: '식사 시작 후', max: _postMealMax, keyPrefix: 'post-meal'),
              const SizedBox(height: GmSpace.s3),
              Text(
                '의료진이 알려준 범위가 있으면 그 값으로 바꿔주세요. 지금 값은 일반적으로 알려진 기준이에요. 전단계이거나 임신 중이면 의료진에게 들은 범위를 적어 주세요.',
                style: GmText.bodySm.copyWith(color: c.inkSoft),
              ),
            ],
          ),
        ),
        if (_invalidRange) ...[
          Text('목표 범위를 다시 확인해 주세요. 빈칸이 없어야 하고, 앞의 수가 더 작아야 해요.', style: GmText.bodySm.copyWith(color: c.ink)),
          const SizedBox(height: GmSpace.s2),
        ],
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

class _RangeRow extends StatelessWidget {
  const _RangeRow({required this.title, required this.detail, this.min, required this.max, required this.keyPrefix});

  final String title;
  final String detail;
  final TextEditingController? min;
  final TextEditingController max;
  final String keyPrefix;

  @override
  Widget build(BuildContext context) {
    final c = context.colors;
    Widget field(TextEditingController controller, String key) => SizedBox(
      width: 64,
      child: TextField(
        key: Key(key),
        controller: controller,
        keyboardType: TextInputType.number,
        inputFormatters: [FilteringTextInputFormatter.digitsOnly, LengthLimitingTextInputFormatter(3)],
        textAlign: TextAlign.center,
        style: GmText.bodyStrong.copyWith(color: c.ink),
        decoration: const InputDecoration(isDense: true),
      ),
    );
    return Container(
      padding: const EdgeInsets.all(GmSpace.s4),
      decoration: BoxDecoration(color: c.surface, borderRadius: BorderRadius.circular(GmRadius.lg)),
      child: Row(
        children: [
          Expanded(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text(title, style: GmText.bodyStrong.copyWith(color: c.ink)),
                Text(detail, style: GmText.bodySm.copyWith(color: c.inkSoft)),
              ],
            ),
          ),
          if (min != null) ...[
            field(min!, '$keyPrefix-min'),
            Text(' – ', style: GmText.body.copyWith(color: c.ink)),
          ] else
            Text('~ ', style: GmText.body.copyWith(color: c.ink)),
          field(max, '$keyPrefix-max'),
        ],
      ),
    );
  }
}
