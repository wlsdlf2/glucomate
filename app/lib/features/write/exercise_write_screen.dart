import 'package:flutter/services.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';
import 'package:uuid/uuid.dart';

import '../../core/api/api_exception.dart';
import '../../core/clock.dart';
import '../../core/theme/gm_colors.dart';
import '../../core/theme/gm_tokens.dart';
import '../../core/widgets/gm_choice_chip.dart';
import '../records/timeline.dart';
import '../reward/wallet_api.dart';
import 'record_forms.dart';
import 'records_api.dart';
import 'write_widgets.dart';

const _kindChips = {
  ExerciseKind.walk: '걷기',
  ExerciseKind.run: '달리기',
  ExerciseKind.strength: '근력',
  ExerciseKind.cycle: '자전거',
  ExerciseKind.other: '기타',
};

const _presetMinutes = [10, 15, 30];

/// S08 운동 적기. '식후 운동' 여부는 서버가 정하므로 저장 전에 안내하지 않는다
class ExerciseWriteScreen extends ConsumerStatefulWidget {
  const ExerciseWriteScreen({super.key, this.edit});

  /// 있으면 고치기 · 지우기
  final ExerciseItem? edit;

  @override
  ConsumerState<ExerciseWriteScreen> createState() => _ExerciseWriteScreenState();
}

class _ExerciseWriteScreenState extends ConsumerState<ExerciseWriteScreen> {
  late ExerciseForm _form;
  bool _custom = false;
  bool _saving = false;
  String? _error;

  /// 마지막으로 보낸 내용 (실패 뒤 다시 보낼 때 멱등 키를 바꿀지)
  Map<String, Object?>? _sentContent;

  @override
  void initState() {
    super.initState();
    // 저장 직전 기준(마지막 지급)을 잡아 두려고 지갑을 미리 불러온다
    ref.read(walletProvider);
    final edit = widget.edit;
    _form = edit != null
        ? (() {
            final form = ExerciseForm.edit(edit);
            return form.copyWith(startedAt: ref.read(localTimeProvider)(form.startedAt));
          })()
        : ExerciseForm(clientRequestId: const Uuid().v4(), startedAt: ref.read(clockProvider)());
    _custom = !_presetMinutes.contains(_form.durationMin);
  }

  bool get _editing => widget.edit != null;

  Future<void> _delete() async {
    setState(() {
      _saving = true;
      _error = null;
    });
    try {
      await ref.read(recordsApiProvider).deleteRecord(RecordKind.exercise, _form.recordId!);
      if (!mounted) return;
      closeAfterSave(context, ref, '지웠어요');
    } on ApiException catch (e) {
      if (!mounted) return;
      setState(() {
        _saving = false;
        _error = saveErrorMessage(e);
      });
    }
  }

  Future<void> _save() async {
    setState(() {
      _saving = true;
      _error = null;
    });
    try {
      final api = ref.read(recordsApiProvider);
      // 고치기(PATCH)는 version으로 겹침을 막아 멱등 키가 없다
      final form = _editing
          ? _form
          : formToSend<ExerciseForm>(
              _form,
              _sentContent,
              (f) => f.content,
              (f) => f.withClientRequestId(const Uuid().v4()),
            );
      _form = form;
      _sentContent = form.content;
      var queued = false;
      final baseline = rewardBaseline(ref);
      if (_editing) {
        await api.updateExercise(form);
      } else {
        queued = (await api.createExercise(form)).queued;
      }
      if (!mounted) return;
      closeAfterSave(
        context,
        ref,
        queued ? queuedMessage : (_editing ? '고쳤어요' : savedMessage),
        reward: rewardFor(context, created: !_editing, queued: queued, baselineId: baseline),
        queued: queued,
      );
    } on ApiException catch (e) {
      if (!mounted) return;
      setState(() {
        _saving = false;
        _error = saveErrorMessage(e);
      });
    }
  }

  Future<void> _enterMinutes() async {
    final minutes = await showDialog<int>(context: context, builder: (_) => const _MinutesDialog());
    if (minutes != null) {
      setState(() {
        _custom = true;
        _form = _form.copyWith(durationMin: minutes);
      });
    }
  }

  Future<void> _pickIntensity() async {
    final intensity = await showModalBottomSheet<ExerciseIntensity>(
      context: context,
      builder: (context) => SafeArea(
        child: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            for (final value in ExerciseIntensity.values)
              ListTile(
                title: Text(value.label),
                selected: value == _form.intensity,
                onTap: () => Navigator.of(context).pop(value),
              ),
          ],
        ),
      ),
    );
    if (intensity != null) setState(() => _form = _form.copyWith(intensity: intensity));
  }

  @override
  Widget build(BuildContext context) {
    final c = context.colors;
    final now = ref.watch(clockProvider)();
    final kinds = _kindChips.entries.toList();
    Widget kindChip(MapEntry<ExerciseKind, String> entry) => GmChoiceChip(
      label: entry.value,
      selected: _form.kind == entry.key,
      onTap: () => setState(() => _form = _form.copyWith(kind: entry.key)),
    );
    return WriteScaffold(
      title: _editing ? '운동 고치기' : '운동 적기',
      onDelete: _editing ? _delete : null,
      saving: _saving,
      error: _error,
      onSave: _form.canSave ? _save : null,
      children: [
        const WriteLabel('무엇을 했나요'),
        ChipRow(children: [for (final entry in kinds.take(3)) kindChip(entry)]),
        const SizedBox(height: GmSpace.s2),
        ChipRow(children: [for (final entry in kinds.skip(3)) kindChip(entry), const SizedBox.shrink()]),
        const WriteLabel('얼마나'),
        Row(
          crossAxisAlignment: CrossAxisAlignment.end,
          children: [
            Text(
              '${_form.durationMin}',
              key: const Key('duration-value'),
              style: GmText.numberXl.copyWith(color: c.ink),
            ),
            const SizedBox(width: GmSpace.s2),
            Padding(
              padding: const EdgeInsets.only(bottom: GmSpace.s2),
              child: Text('분', style: GmText.body.copyWith(color: c.inkSoft)),
            ),
          ],
        ),
        const SizedBox(height: GmSpace.s3),
        Wrap(
          spacing: GmSpace.s2,
          children: [
            for (final minutes in _presetMinutes)
              GmChoiceChip(
                label: '$minutes분',
                selected: !_custom && _form.durationMin == minutes,
                onTap: () => setState(() {
                  _custom = false;
                  _form = _form.copyWith(durationMin: minutes);
                }),
              ),
            GmChoiceChip(label: '직접', selected: _custom, onTap: _enterMinutes),
          ],
        ),
        SettingsCard(
          rows: [
            SettingsRow(
              key: const Key('intensity-row'),
              label: '강도',
              value: _form.intensity.label,
              onTap: _pickIntensity,
            ),
            SettingsRow(
              label: '시작 시각',
              value: recordTimeLabel(_form.startedAt, now),
              onTap: () async {
                final picked = await pickRecordTime(context, initial: _form.startedAt, now: now);
                if (picked != null) setState(() => _form = _form.copyWith(startedAt: picked));
              },
            ),
          ],
        ),
      ],
    );
  }
}

class _MinutesDialog extends StatefulWidget {
  const _MinutesDialog();

  @override
  State<_MinutesDialog> createState() => _MinutesDialogState();
}

class _MinutesDialogState extends State<_MinutesDialog> {
  final _controller = TextEditingController();

  @override
  void dispose() {
    _controller.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    return AlertDialog(
      title: const Text('몇 분 했나요?'),
      content: TextField(
        key: const Key('duration-input'),
        controller: _controller,
        autofocus: true,
        keyboardType: TextInputType.number,
        inputFormatters: [FilteringTextInputFormatter.digitsOnly, LengthLimitingTextInputFormatter(3)],
        decoration: const InputDecoration(suffixText: '분'),
      ),
      actions: [
        TextButton(onPressed: () => Navigator.of(context).pop(), child: const Text('취소')),
        TextButton(onPressed: () => Navigator.of(context).pop(int.tryParse(_controller.text)), child: const Text('확인')),
      ],
    );
  }
}
