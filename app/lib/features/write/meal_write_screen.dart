import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';
import 'package:uuid/uuid.dart';

import '../../core/api/api_exception.dart';
import '../../core/clock.dart';
import '../../core/widgets/gm_choice_chip.dart';
import '../../core/widgets/gm_text_field.dart';
import '../mission/mission_api.dart';
import '../records/timeline.dart';
import '../records/timeline_rows.dart';
import '../reward/wallet_api.dart';
import 'record_forms.dart';
import 'records_api.dart';
import 'write_widgets.dart';

/// S07 식사 적기. 끼니는 시간대로 기본값, 메뉴 · 탄수 정도는 고르지 않아도 된다. [edit]가 있으면 고치기 · 지우기
class MealWriteScreen extends ConsumerStatefulWidget {
  const MealWriteScreen({super.key, this.edit, this.initialMealType});

  final MealItem? edit;

  /// 새 기록의 끼니 (끼니 확인 알림에서 열 때). 없으면 시각으로 고른다
  final MealType? initialMealType;

  @override
  ConsumerState<MealWriteScreen> createState() => _MealWriteScreenState();
}

class _MealWriteScreenState extends ConsumerState<MealWriteScreen> {
  /// 칩 한두 줄에 들어가는 만큼
  static const _maxFavorites = 6;

  late MealForm _form;
  final _menu = TextEditingController();
  bool _saving = false;
  String? _error;

  /// 마지막으로 보낸 내용 (실패 뒤 다시 보낼 때 멱등 키를 바꿀지)
  Map<String, Object?>? _sentContent;

  @override
  void initState() {
    super.initState();
    // 저장 직전 기준(마지막 지급)을 잡아 두려고 지갑을 미리 불러온다
    ref.read(walletProvider);
    // 직접 입력해도 자주 먹는 메뉴 칩의 선택 표시가 따라오게
    _menu.addListener(_onMenuChanged);
    final now = ref.read(clockProvider)();
    final edit = widget.edit;
    _form = edit != null
        ? (() {
            final form = MealForm.edit(edit);
            return form.copyWith(eatenAt: ref.read(localTimeProvider)(form.eatenAt));
          })()
        : MealForm(
            clientRequestId: const Uuid().v4(),
            mealType: widget.initialMealType ?? mealTypeFor(now),
            eatenAt: now,
          );
    _menu.text = _form.menu;
  }

  bool get _editing => widget.edit != null;

  Future<void> _delete() async {
    setState(() {
      _saving = true;
      _error = null;
    });
    try {
      await ref.read(recordsApiProvider).deleteRecord(RecordKind.meal, _form.recordId!);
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

  @override
  void dispose() {
    _menu
      ..removeListener(_onMenuChanged)
      ..dispose();
    super.dispose();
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
          ? _form.copyWith(menu: _menu.text)
          : formToSend<MealForm>(
              _form.copyWith(menu: _menu.text),
              _sentContent,
              (f) => f.content,
              (f) => f.withClientRequestId(const Uuid().v4()),
            );
      _form = form;
      _sentContent = form.content;
      final baseline = rewardBaseline(ref);
      final saved = _editing ? await api.updateMeal(form) : await api.createMeal(form);
      if (!mounted) return;
      final alarmAt = saved.postMealAlarmAt;
      closeAfterSave(
        context,
        ref,
        saved.queued
            ? queuedMessage
            : alarmAt == null
            ? (_editing ? '고쳤어요' : savedMessage)
            : '${formatTime(ref.read(localTimeProvider)(alarmAt))}에 식후 혈당을 알려드릴게요',
        reward: rewardFor(context, created: !_editing, queued: saved.queued, baselineId: baseline),
        queued: saved.queued,
      );
    } on ApiException catch (e) {
      if (!mounted) return;
      setState(() {
        _saving = false;
        _error = saveErrorMessage(e);
      });
    }
  }

  void _onMenuChanged() => setState(() {});

  @override
  Widget build(BuildContext context) {
    final now = ref.watch(clockProvider)();
    final carbsG = _form.carbsG;
    final favorites = ref.watch(favoriteMenusProvider).value ?? const <String>[];
    // 새 기록만: 지금 고른 끼니와 이어지는 진행 중 실험
    final mission = _editing
        ? null
        : ref
              .watch(missionListProvider)
              .value
              ?.where((m) => m.inProgress && m.linksMeal && m.targetMealType == _form.mealType)
              .firstOrNull;
    return WriteScaffold(
      title: _editing ? '식사 고치기' : '식사 적기',
      onDelete: _editing ? _delete : null,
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
        if (favorites.isNotEmpty) ...[
          const WriteLabel('자주 먹는 메뉴'),
          ChipRow(
            children: [
              for (final name in favorites.take(_maxFavorites))
                GmChoiceChip(
                  label: name,
                  selected: _menu.text.trim() == name,
                  onTap: () => setState(() => _menu.text = name),
                ),
            ],
          ),
        ],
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
        if (carbsG != null && _form.carbs == null)
          Padding(
            padding: const EdgeInsets.only(top: 8),
            child: Text('탄수 ${carbsG}g로 적었어요. 정도를 고르면 바뀌어요.', style: Theme.of(context).textTheme.bodySmall),
          ),
        if (mission != null) ...[
          const WriteLabel('이번 주 실험과 연결할까요?'),
          Text(mission.title, style: Theme.of(context).textTheme.bodyMedium),
          CheckboxListTile(
            key: const Key('meal-mission'),
            contentPadding: EdgeInsets.zero,
            controlAffinity: ListTileControlAffinity.leading,
            value: _form.missionId == mission.id,
            title: Text('이번 ${mission.targetMealType!.label}을 실험에 넣기'),
            onChanged: (checked) => setState(() => _form = _form.withMission(checked == true ? mission.id : null)),
          ),
        ],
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
