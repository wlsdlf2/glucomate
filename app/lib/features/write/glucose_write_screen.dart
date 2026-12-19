import 'dart:async';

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
import '../records/timeline_api.dart';
import '../records/timeline_rows.dart';
import '../reward/wallet_api.dart';
import 'record_forms.dart';
import 'records_api.dart';
import 'safety_notice_screen.dart';
import 'write_widgets.dart';

const _contextChips = {
  GlucoseContext.fasting: '공복',
  GlucoseContext.beforeMeal: '식전',
  GlucoseContext.afterMeal: '식후',
  GlucoseContext.bedtime: '취침 전',
  GlucoseContext.exercise: '운동 전후',
  GlucoseContext.other: '기타',
};

/// S06 혈당 적기. 측정 구분 기본값은 서버의 공복 제안으로 정한다 (홈 공복 타일에서 열면 공복).
/// [edit]가 있으면 그 기록을 불러와 고치기 · 지우기
class GlucoseWriteScreen extends ConsumerStatefulWidget {
  const GlucoseWriteScreen({super.key, this.initialContext, this.edit});

  final GlucoseContext? initialContext;
  final GlucoseRef? edit;

  @override
  ConsumerState<GlucoseWriteScreen> createState() => _GlucoseWriteScreenState();
}

class _GlucoseWriteScreenState extends ConsumerState<GlucoseWriteScreen> {
  late GlucoseForm _form;
  final _value = TextEditingController();
  bool _suggested = false;
  bool _contextTouched = false;
  bool _saving = false;
  String? _error;

  /// 마지막으로 보낸 내용 (실패 뒤 다시 보낼 때 멱등 키를 바꿀지)
  Map<String, Object?>? _sentContent;

  /// 낮거나 매우 높은 수치로 저장됨: 안내를 보여 준다
  GlucoseSaved? _saved;

  /// 고칠 기록을 불러오는 중 · 못 불러옴
  bool _loading = false;
  String? _loadError;
  bool _loadRetryable = false;

  bool get _editing => widget.edit != null;

  @override
  void initState() {
    super.initState();
    // 저장 직전 기준(마지막 지급)을 잡아 두려고 지갑을 미리 불러온다
    ref.read(walletProvider);
    final now = ref.read(clockProvider)();
    _form = GlucoseForm(
      clientRequestId: const Uuid().v4(),
      measuredAt: now,
      context: widget.initialContext ?? GlucoseContext.other,
    );
    if (_editing) {
      _load();
    } else if (widget.initialContext == null) {
      _askFastingSuggestion(now);
    }
  }

  Future<void> _load() async {
    final edit = widget.edit!;
    setState(() {
      _loading = true;
      _loadError = null;
    });
    try {
      final record = await ref.read(recordsApiProvider).findGlucose(edit.id, edit.measuredAt);
      if (!mounted) return;
      setState(() {
        _loading = false;
        if (record == null) {
          _loadError = '기록을 찾지 못했어요. 이미 지워졌을 수 있어요.';
          _loadRetryable = false;
        } else {
          final form = GlucoseForm.edit(record);
          // 고르는 시각과 같은 기준(사용자 시각)으로 둔다. 기기 타임존 = 프로필 타임존은 앱 시작 때 맞춘다
          _form = form.copyWith(measuredAt: ref.read(localTimeProvider)(form.measuredAt));
          _value.text = _form.valueText;
        }
      });
    } on ApiException catch (e) {
      if (!mounted) return;
      setState(() {
        _loading = false;
        _loadError = e.message;
        _loadRetryable = true;
      });
    }
  }

  Future<void> _delete() async {
    setState(() {
      _saving = true;
      _error = null;
    });
    try {
      await ref.read(recordsApiProvider).deleteRecord(RecordKind.glucose, _form.recordId!);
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
    _value.dispose();
    super.dispose();
  }

  Future<void> _askFastingSuggestion(DateTime measuredAt) async {
    try {
      final suggested = await ref.read(recordsApiProvider).fastingSuggested(measuredAt);
      if (!mounted || !suggested || _contextTouched) return;
      setState(() {
        _suggested = true;
        _form = _form.copyWith(context: GlucoseContext.fasting);
      });
    } on ApiException {
      // 제안을 못 받아도 직접 고르면 된다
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
          : formToSend<GlucoseForm>(
              _form,
              _sentContent,
              (f) => f.content,
              (f) => f.withClientRequestId(const Uuid().v4()),
            );
      _form = form;
      _sentContent = form.content;
      final baseline = rewardBaseline(ref);
      final saved = _editing ? await api.updateGlucose(form) : await api.createGlucose(form);
      if (!mounted) return;
      // 낮은 · 매우 높은 수치 안내 화면에서는 별사탕 안내를 띄우지 않는다 (안내에만 집중하게)
      if (saved.safetyNotice == null) {
        closeAfterSave(
          context,
          ref,
          saved.queued ? queuedMessage : (_editing ? '고쳤어요' : savedMessage),
          reward: rewardFor(context, created: !_editing, queued: saved.queued, baselineId: baseline),
          queued: saved.queued,
        );
        return;
      }
      // 안내는 이 화면 안에서 보여 준다. 새 경로로 바꾸면 go_router가 관리하는 이 화면이 스택에 남는다
      ref.invalidate(timelineProvider);
      unawaited(refreshWalletSoon(ProviderScope.containerOf(context, listen: false)));
      setState(() {
        _saving = false;
        _saved = saved;
      });
    } on ApiException catch (e) {
      if (!mounted) return;
      setState(() {
        _saving = false;
        _error = saveErrorMessage(e);
      });
    }
  }

  /// 안내의 '다시 재기': 새 기록으로 처음부터 (새 멱등 키)
  void _startOver() {
    final now = ref.read(clockProvider)();
    _value.clear();
    setState(() {
      _saved = null;
      _suggested = false;
      _form = GlucoseForm(clientRequestId: const Uuid().v4(), measuredAt: now, context: _form.context);
      _sentContent = null;
    });
  }

  @override
  Widget build(BuildContext context) {
    final c = context.colors;
    final now = ref.watch(clockProvider)();
    final saved = _saved;
    if (_loading || _loadError != null) {
      return LoadingOrMessage(title: '혈당 고치기', message: _loadError, onRetry: _loadRetryable ? _load : null);
    }
    if (saved != null) {
      return SafetyNoticeScreen(
        notice: saved.safetyNotice!,
        saved: saved,
        onAgain: _startOver,
        onDone: () => Navigator.of(context).pop(),
      );
    }
    return WriteScaffold(
      title: _editing ? '혈당 고치기' : '혈당 적기',
      onDelete: _editing ? _delete : null,
      saving: _saving,
      error: _error,
      onSave: _form.canSave ? _save : null,
      children: [
        Wrap(
          spacing: GmSpace.s2,
          runSpacing: GmSpace.s2,
          children: [
            for (final MapEntry(key: value, value: label) in _contextChips.entries)
              GmChoiceChip(
                label: label,
                selected: _form.context == value,
                onTap: () => setState(() {
                  _contextTouched = true;
                  _suggested = false;
                  _form = _form.copyWith(context: value);
                }),
              ),
          ],
        ),
        if (_suggested)
          Padding(
            padding: const EdgeInsets.only(top: GmSpace.s3),
            child: Text("마지막 식사 후 시간이 충분히 지나 '공복'으로 골랐어요", style: GmText.bodySm.copyWith(color: c.inkSoft)),
          ),
        Container(
          margin: const EdgeInsets.only(top: GmSpace.s4),
          padding: const EdgeInsets.all(GmSpace.s5),
          decoration: BoxDecoration(color: c.surface, borderRadius: BorderRadius.circular(GmRadius.lg)),
          child: Column(
            children: [
              Text('수치', style: GmText.label.copyWith(color: c.inkSoft)),
              Row(
                mainAxisAlignment: MainAxisAlignment.center,
                crossAxisAlignment: CrossAxisAlignment.end,
                children: [
                  SizedBox(
                    width: 160,
                    child: TextField(
                      key: const Key('glucose-value'),
                      controller: _value,
                      keyboardType: TextInputType.number,
                      inputFormatters: [FilteringTextInputFormatter.digitsOnly, LengthLimitingTextInputFormatter(3)],
                      textAlign: TextAlign.center,
                      style: GmText.numberXl.copyWith(color: c.ink),
                      decoration: InputDecoration(
                        hintText: '000',
                        hintStyle: GmText.numberXl.copyWith(color: c.line),
                        border: UnderlineInputBorder(borderSide: BorderSide(color: c.primaryTint, width: 3)),
                        enabledBorder: UnderlineInputBorder(borderSide: BorderSide(color: c.primaryTint, width: 3)),
                        focusedBorder: UnderlineInputBorder(borderSide: BorderSide(color: c.primary, width: 3)),
                      ),
                      onChanged: (text) => setState(() => _form = _form.copyWith(valueText: text)),
                    ),
                  ),
                  const SizedBox(width: GmSpace.s2),
                  Padding(
                    padding: const EdgeInsets.only(bottom: GmSpace.s3),
                    child: Text('mg/dL', style: GmText.body.copyWith(color: c.inkSoft)),
                  ),
                ],
              ),
            ],
          ),
        ),
        SettingsCard(
          rows: [
            SettingsRow(
              label: '측정 시각',
              value: recordTimeLabel(_form.measuredAt, now),
              onTap: () async {
                final picked = await pickRecordTime(context, initial: _form.measuredAt, now: now);
                if (picked != null) setState(() => _form = _form.copyWith(measuredAt: picked));
              },
            ),
            SettingsRow(
              label: '메모',
              value: _form.memo.trim().isEmpty ? '선택' : _form.memo.trim(),
              muted: _form.memo.trim().isEmpty,
              onTap: () async {
                final memo = await _editMemo(context, _form.memo);
                if (memo != null) setState(() => _form = _form.copyWith(memo: memo));
              },
            ),
          ],
        ),
      ],
    );
  }
}

Future<String?> _editMemo(BuildContext context, String initial) => showModalBottomSheet<String>(
  context: context,
  isScrollControlled: true,
  builder: (context) => _MemoSheet(initial: initial),
);

class _MemoSheet extends StatefulWidget {
  const _MemoSheet({required this.initial});

  final String initial;

  @override
  State<_MemoSheet> createState() => _MemoSheetState();
}

class _MemoSheetState extends State<_MemoSheet> {
  late final _controller = TextEditingController(text: widget.initial);

  @override
  void dispose() {
    _controller.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    return Padding(
      padding: EdgeInsets.fromLTRB(
        GmSpace.s5,
        GmSpace.s5,
        GmSpace.s5,
        MediaQuery.viewInsetsOf(context).bottom + GmSpace.s5,
      ),
      child: Column(
        mainAxisSize: MainAxisSize.min,
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          TextField(
            key: const Key('memo-input'),
            controller: _controller,
            autofocus: true,
            maxLines: 3,
            decoration: const InputDecoration(hintText: '예: 운동하고 30분 뒤'),
          ),
          const SizedBox(height: GmSpace.s3),
          FilledButton(onPressed: () => Navigator.of(context).pop(_controller.text), child: const Text('확인')),
        ],
      ),
    );
  }
}
