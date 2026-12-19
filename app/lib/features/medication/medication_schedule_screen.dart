import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';

import '../../core/api/api_exception.dart';
import '../../core/theme/gm_colors.dart';
import '../../core/theme/gm_tokens.dart';
import '../../core/widgets/gm_button.dart';
import '../../core/widgets/gm_choice_chip.dart';
import '../../core/widgets/gm_text_field.dart';
import '../../core/widgets/show_error.dart';
import '../insight/insight_widgets.dart';
import '../write/write_widgets.dart';
import 'medication.dart';
import 'medication_api.dart';

const medicationPath = '/medication';

/// 마이 › 복약 일정 (디자인 Medication): 시점 목록 · 추가 · 지우기
class MedicationScheduleScreen extends ConsumerWidget {
  const MedicationScheduleScreen({super.key});

  Future<void> _delete(BuildContext context, WidgetRef ref, MedicationSchedule schedule) async {
    final ok = await showDialog<bool>(
      context: context,
      builder: (context) => AlertDialog(
        title: const Text('이 시점을 지울까요?'),
        content: const Text('지금까지 체크한 기록은 남아요.'),
        actions: [
          TextButton(onPressed: () => Navigator.of(context).pop(false), child: const Text('취소')),
          TextButton(onPressed: () => Navigator.of(context).pop(true), child: const Text('지우기')),
        ],
      ),
    );
    if (ok != true) return;
    try {
      await ref.read(medicationApiProvider).delete(schedule.id);
      ref
        ..invalidate(medicationSchedulesProvider)
        ..invalidate(medicationDayProvider);
    } on ApiException catch (e) {
      if (context.mounted) showApiError(context, e);
    }
  }

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final c = context.colors;
    final schedules = ref.watch(medicationSchedulesProvider);
    return Scaffold(
      backgroundColor: c.bg,
      appBar: AppBar(
        backgroundColor: c.bg,
        title: Text('복약 일정', style: GmText.title.copyWith(color: c.ink, fontSize: 20)),
      ),
      body: SafeArea(
        top: false,
        child: Padding(
          padding: const EdgeInsets.symmetric(horizontal: GmSpace.s5),
          child: switch (schedules) {
            AsyncValue(:final value?) => ListView(
              children: [
                if (value.isEmpty)
                  Padding(
                    padding: const EdgeInsets.symmetric(vertical: GmSpace.s4),
                    child: Text('드시는 약이 있으면 시점을 추가해 주세요', style: GmText.body.copyWith(color: c.ink)),
                  ),
                for (final s in value)
                  Card(
                    color: c.surface,
                    elevation: 0,
                    child: ListTile(
                      title: Text(s.title, style: GmText.bodyStrong.copyWith(color: c.ink)),
                      subtitle: Text(s.subtitle, style: GmText.bodySm.copyWith(color: c.inkSoft)),
                      trailing: IconButton(
                        tooltip: '지우기',
                        icon: const Icon(Icons.delete_outline),
                        onPressed: () => _delete(context, ref, s),
                      ),
                    ),
                  ),
                const SizedBox(height: GmSpace.s3),
                GmButton.secondary(
                  label: '시점 추가',
                  onPressed: () => Navigator.of(context).push(
                    MaterialPageRoute<void>(
                      builder: (_) =>
                          _AddSchedule(taken: {for (final s in value) s.slot}..remove(MedicationSlot.custom)),
                    ),
                  ),
                ),
                const SizedBox(height: GmSpace.s3),
                Text(
                  medicationNotice,
                  style: GmText.label.copyWith(color: c.inkSoft, fontWeight: FontWeight.w400),
                ),
              ],
            ),
            AsyncValue(:final error?) => InsightError(
              error: error,
              onRetry: () => ref.invalidate(medicationSchedulesProvider),
            ),
            _ => const Center(child: CircularProgressIndicator()),
          },
        ),
      ),
    );
  }
}

const _weekdays = ['월', '화', '수', '목', '금', '토', '일'];

/// 시점 하나 추가: 시점 · (직접 시각) · 별칭(선택) · 매일/요일
class _AddSchedule extends ConsumerStatefulWidget {
  const _AddSchedule({required this.taken});

  /// 이미 일정이 있는 시점 (직접 시각은 여러 개 가능)
  final Set<MedicationSlot> taken;

  @override
  ConsumerState<_AddSchedule> createState() => _AddScheduleState();
}

class _AddScheduleState extends ConsumerState<_AddSchedule> {
  MedicationSlot? _slot;
  TimeOfDay? _time;
  bool _byDays = false;
  final _days = <int>{};
  final _label = TextEditingController();
  bool _saving = false;

  @override
  void dispose() {
    _label.dispose();
    super.dispose();
  }

  bool get _ready =>
      _slot != null && (_slot != MedicationSlot.custom || _time != null) && (!_byDays || _days.isNotEmpty);

  Future<void> _save() async {
    final label = _label.text.trim();
    final time = _time;
    setState(() => _saving = true);
    try {
      await ref
          .read(medicationApiProvider)
          .create(
            MedicationScheduleInput(
              slot: _slot!,
              customTime: time == null || _slot != MedicationSlot.custom
                  ? null
                  : '${time.hour.toString().padLeft(2, '0')}:${time.minute.toString().padLeft(2, '0')}',
              labels: label.isEmpty ? const [] : [label],
              repeat: _byDays ? 'DAYS_OF_WEEK' : 'DAILY',
              daysOfWeek: _byDays ? (_days.toList()..sort()) : const [],
            ),
          );
      if (!mounted) return;
      ref
        ..invalidate(medicationSchedulesProvider)
        ..invalidate(medicationDayProvider);
      Navigator.of(context).pop();
    } on ApiException catch (e) {
      if (!mounted) return;
      setState(() => _saving = false);
      showApiError(context, e);
    }
  }

  @override
  Widget build(BuildContext context) {
    final c = context.colors;
    return Scaffold(
      backgroundColor: c.bg,
      appBar: AppBar(
        backgroundColor: c.bg,
        title: Text('시점 추가', style: GmText.title.copyWith(color: c.ink, fontSize: 20)),
      ),
      body: SafeArea(
        top: false,
        child: Padding(
          padding: const EdgeInsets.symmetric(horizontal: GmSpace.s5),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: [
              Expanded(
                child: ListView(
                  children: [
                    const WriteLabel('약은 언제 드시나요?'),
                    Wrap(
                      key: const Key('slot-chips'),
                      spacing: GmSpace.s2,
                      runSpacing: GmSpace.s2,
                      children: [
                        for (final slot in MedicationSlot.values)
                          if (!widget.taken.contains(slot))
                            GmChoiceChip(
                              label: slot.label,
                              selected: _slot == slot,
                              onTap: () => setState(() => _slot = slot),
                            ),
                      ],
                    ),
                    if (_slot == MedicationSlot.custom)
                      TextButton(
                        onPressed: () async {
                          final picked = await showTimePicker(
                            context: context,
                            initialTime: _time ?? const TimeOfDay(hour: 21, minute: 0),
                          );
                          if (picked != null) setState(() => _time = picked);
                        },
                        child: Text(_time == null ? '시각 고르기' : _time!.format(context)),
                      ),
                    const SizedBox(height: GmSpace.s2),
                    GmTextField(
                      key: const Key('medication-label'),
                      controller: _label,
                      label: '별칭 (선택)',
                      hint: '예: 아침 약',
                    ),
                    const WriteLabel('주기'),
                    ChipRow(
                      children: [
                        GmChoiceChip(label: '매일', selected: !_byDays, onTap: () => setState(() => _byDays = false)),
                        GmChoiceChip(label: '요일', selected: _byDays, onTap: () => setState(() => _byDays = true)),
                      ],
                    ),
                    if (_byDays)
                      Wrap(
                        spacing: GmSpace.s1,
                        children: [
                          for (var d = 1; d <= 7; d++)
                            GmChoiceChip(
                              label: _weekdays[d - 1],
                              selected: _days.contains(d),
                              onTap: () => setState(() => _days.contains(d) ? _days.remove(d) : _days.add(d)),
                            ),
                        ],
                      ),
                    const SizedBox(height: GmSpace.s3),
                    Text('시점마다 알림은 하나만 가요.', style: GmText.bodySm.copyWith(color: c.inkSoft)),
                  ],
                ),
              ),
              GmButton(label: '저장', loading: _saving, onPressed: _ready && !_saving ? _save : null),
              const SizedBox(height: GmSpace.s3),
            ],
          ),
        ),
      ),
    );
  }
}
