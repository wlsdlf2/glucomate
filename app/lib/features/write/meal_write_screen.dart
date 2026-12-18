import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';
import 'package:uuid/uuid.dart';

import '../../core/api/api_exception.dart';
import '../../core/clock.dart';
import '../../core/widgets/gm_choice_chip.dart';
import '../../core/widgets/gm_text_field.dart';
import '../records/timeline.dart';
import '../records/timeline_rows.dart';
import 'record_forms.dart';
import 'records_api.dart';
import 'write_widgets.dart';

/// S07 식사 적기. 끼니는 시간대로 기본값, 메뉴 · 탄수 정도는 고르지 않아도 된다
class MealWriteScreen extends ConsumerStatefulWidget {
  const MealWriteScreen({super.key});

  @override
  ConsumerState<MealWriteScreen> createState() => _MealWriteScreenState();
}

class _MealWriteScreenState extends ConsumerState<MealWriteScreen> {
  late MealForm _form;
  final _menu = TextEditingController();
  bool _saving = false;
  String? _error;

  /// 마지막으로 보낸 내용 (실패 뒤 다시 보낼 때 멱등 키를 바꿀지)
  Map<String, Object?>? _sentContent;

  @override
  void initState() {
    super.initState();
    final now = ref.read(clockProvider)();
    _form = MealForm(clientRequestId: const Uuid().v4(), mealType: mealTypeFor(now), eatenAt: now);
  }

  @override
  void dispose() {
    _menu.dispose();
    super.dispose();
  }

  Future<void> _save() async {
    setState(() {
      _saving = true;
      _error = null;
    });
    try {
      final form = formToSend<MealForm>(
        _form.copyWith(menu: _menu.text),
        _sentContent,
        (f) => f.content,
        (f) => f.withClientRequestId(const Uuid().v4()),
      );
      _form = form;
      _sentContent = form.content;
      final saved = await ref.read(recordsApiProvider).createMeal(form);
      if (!mounted) return;
      final alarmAt = saved.postMealAlarmAt;
      closeAfterSave(
        context,
        ref,
        alarmAt == null ? '저장했어요' : '${formatTime(ref.read(localTimeProvider)(alarmAt))}에 식후 혈당을 알려드릴게요',
      );
    } on ApiException catch (e) {
      if (!mounted) return;
      setState(() {
        _saving = false;
        _error = saveErrorMessage(e);
      });
    }
  }

  @override
  Widget build(BuildContext context) {
    final now = ref.watch(clockProvider)();
    return WriteScaffold(
      title: '식사 적기',
      saving: _saving,
      error: _error,
      onSave: _save,
      children: [
        ChipRow(
          children: [
            for (final type in MealType.values)
              GmChoiceChip(
                label: type.label,
                selected: _form.mealType == type,
                onTap: () => setState(() => _form = _form.copyWith(mealType: type)),
              ),
          ],
        ),
        const SizedBox(height: 4),
        GmTextField(key: const Key('meal-menu'), controller: _menu, label: '메뉴', hint: '예: 김치찌개, 흰쌀밥'),
        const WriteLabel('탄수화물 양'),
        ChipRow(
          children: [
            for (final level in CarbsLevel.values)
              GmChoiceChip(
                label: level.label,
                selected: _form.carbs == level,
                onTap: () => setState(() => _form = _form.toggleCarbs(level)),
              ),
          ],
        ),
        SettingsCard(
          rows: [
            SettingsRow(
              label: '먹은 시각',
              value: recordTimeLabel(_form.eatenAt, now),
              onTap: () async {
                final picked = await pickRecordTime(context, initial: _form.eatenAt, now: now);
                if (picked != null) setState(() => _form = _form.copyWith(eatenAt: picked));
              },
            ),
          ],
        ),
      ],
    );
  }
}
