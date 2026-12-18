import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';
import 'package:material_ui/material_ui.dart';

import '../../core/api/api_exception.dart';
import '../../core/clock.dart';
import '../../core/theme/gm_colors.dart';
import '../../core/theme/gm_tokens.dart';
import '../../core/widgets/gm_button.dart';
import '../outbox/outbox_providers.dart';
import '../outbox/unsent_screen.dart';
import 'timeline_api.dart';
import 'timeline_rows.dart';
import 'write_routes.dart';

/// 기록 탭 제목: "12월 16일 기록"
String recordsTitle(DateTime date) => '${date.month}월 ${date.day}일 기록';

/// S09 기록 탭: 하루 타임라인. 날짜를 옮겨 볼 수 있고 오늘 다음 날로는 갈 수 없다
class RecordsScreen extends ConsumerStatefulWidget {
  const RecordsScreen({super.key});

  @override
  ConsumerState<RecordsScreen> createState() => _RecordsScreenState();
}

class _RecordsScreenState extends ConsumerState<RecordsScreen> {
  DateTime? _date;
  late final AppLifecycleListener _lifecycle;

  @override
  void initState() {
    super.initState();
    // 앱으로 돌아오면 '오늘'을 다시 잡고 기록을 새로 불러온다
    _lifecycle = AppLifecycleListener(
      onResume: () {
        ref.invalidate(timelineProvider);
        setState(() {});
      },
    );
  }

  @override
  void dispose() {
    _lifecycle.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final today = dateOnly(ref.watch(clockProvider)());
    final date = _date ?? today;
    final c = context.colors;
    return SafeArea(
      key: const Key('screen-records'),
      bottom: false,
      child: Padding(
        padding: const EdgeInsets.symmetric(horizontal: GmSpace.s5),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            const SizedBox(height: GmSpace.s4),
            Row(
              children: [
                _RoundIconButton(
                  key: const Key('records-prev-day'),
                  icon: Icons.chevron_left,
                  label: '전날',
                  onPressed: () => setState(() => _date = DateTime(date.year, date.month, date.day - 1)),
                ),
                Expanded(
                  child: Text(
                    recordsTitle(date),
                    textAlign: TextAlign.center,
                    style: GmText.title.copyWith(color: c.ink),
                  ),
                ),
                _RoundIconButton(
                  key: const Key('records-next-day'),
                  icon: Icons.chevron_right,
                  label: '다음 날',
                  onPressed: date.isBefore(today)
                      ? () => setState(() => _date = DateTime(date.year, date.month, date.day + 1))
                      : null,
                ),
              ],
            ),
            const SizedBox(height: GmSpace.s3),
            const _UnsentNotice(),
            Expanded(child: _DayBody(date: date)),
            const SizedBox(height: GmSpace.s2),
            const _WriteButtons(),
            const SizedBox(height: GmSpace.s3),
          ],
        ),
      ),
    );
  }
}

class _DayBody extends ConsumerWidget {
  const _DayBody({required this.date});

  final DateTime date;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final c = context.colors;
    final timeline = ref.watch(timelineProvider(date));
    final toLocal = ref.watch(localTimeProvider);
    return RefreshIndicator(
      onRefresh: () => ref.refresh(timelineProvider(date).future),
      child: switch (timeline) {
        AsyncData(:final value) => () {
          final rows = withQueuedRows(
            timelineRows(value, toLocal: toLocal),
            queuedRows(ref.watch(outboxItemsProvider), date, toLocal: toLocal),
          );
          if (rows.isEmpty) return _Message(text: '아직 기록이 없어요', detail: '아래 버튼으로 첫 기록을 남겨 보세요');
          final note = alarmNote(rows);
          return ListView(
            children: [
              Container(
                padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 2),
                decoration: BoxDecoration(color: c.surface, borderRadius: BorderRadius.circular(GmRadius.lg)),
                child: Column(
                  children: [
                    for (final (i, row) in rows.indexed)
                      _RowTile(row: row, last: i == rows.length - 1, onTap: _editorFor(context, row.ref)),
                  ],
                ),
              ),
              if (note != null)
                Padding(
                  padding: const EdgeInsets.only(top: GmSpace.s2),
                  child: Text(
                    note,
                    style: GmText.label.copyWith(color: c.inkSoft, fontWeight: FontWeight.w400),
                  ),
                ),
            ],
          );
        }(),
        AsyncError(:final error) => _Message(
          text: error is ApiException ? error.message : '기록을 불러오지 못했어요.',
          action: GmButton.secondary(label: '다시 시도', onPressed: () => ref.invalidate(timelineProvider(date))),
        ),
        _ => const Center(child: CircularProgressIndicator()),
      },
    );
  }
}

/// 행을 누르면 그 기록 고치기 (대기 행은 누를 수 없음)
VoidCallback? _editorFor(BuildContext context, RecordRef? ref) => switch (ref) {
  GlucoseRef() => () => context.push(WriteRoutes.glucose, extra: ref),
  MealRef(:final meal) => () => context.push(WriteRoutes.meal, extra: meal),
  ExerciseRef(:final exercise) => () => context.push(WriteRoutes.exercise, extra: exercise),
  null => null,
};

class _RowTile extends StatelessWidget {
  const _RowTile({required this.row, required this.last, this.onTap});

  final TimelineRow row;
  final bool last;
  final VoidCallback? onTap;

  @override
  Widget build(BuildContext context) {
    final c = context.colors;
    final subtitle = row.subtitle;
    return InkWell(
      onTap: onTap,
      child: Container(
        constraints: const BoxConstraints(minHeight: 52),
        padding: const EdgeInsets.symmetric(vertical: 6),
        decoration: BoxDecoration(
          border: last ? null : Border(bottom: BorderSide(color: c.bg)),
        ),
        child: Row(
          children: [
            SizedBox(
              width: 46,
              child: Text(
                row.time,
                style: TextStyle(fontFamily: GmText.display, fontSize: 15, color: c.inkSoft),
              ),
            ),
            const SizedBox(width: GmSpace.s2),
            Expanded(
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Text(
                    row.title,
                    style: GmText.body.copyWith(color: c.ink, fontWeight: FontWeight.w500),
                  ),
                  if (subtitle != null && subtitle.isNotEmpty)
                    Text(
                      subtitle,
                      style: GmText.label.copyWith(color: c.inkSoft, fontWeight: FontWeight.w400),
                    ),
                ],
              ),
            ),
            if (row.value != null)
              Text(
                row.value!,
                style: TextStyle(fontFamily: GmText.display, fontSize: 20, color: c.ink),
              ),
            if (row.status != null) Text(row.status!, style: GmText.bodySm.copyWith(color: c.inkSoft)),
          ],
        ),
      ),
    );
  }
}

class _Message extends StatelessWidget {
  const _Message({required this.text, this.detail, this.action});

  final String text;
  final String? detail;
  final Widget? action;

  @override
  Widget build(BuildContext context) {
    final c = context.colors;
    // 당겨서 새로 고침이 되도록 스크롤되는 목록 안에 둔다
    return ListView(
      children: [
        const SizedBox(height: 48),
        Text(
          text,
          textAlign: TextAlign.center,
          style: GmText.bodyStrong.copyWith(color: c.ink),
        ),
        if (detail != null)
          Text(
            detail!,
            textAlign: TextAlign.center,
            style: GmText.bodySm.copyWith(color: c.inkSoft),
          ),
        if (action != null) ...[const SizedBox(height: GmSpace.s4), Center(child: action)],
      ],
    );
  }
}

class _WriteButtons extends StatelessWidget {
  const _WriteButtons();

  @override
  Widget build(BuildContext context) {
    Widget button(String label, String route) => Expanded(
      child: _PillButton(label: label, onPressed: () => context.push(route)),
    );
    return Row(
      children: [
        button('+ 혈당', WriteRoutes.glucose),
        const SizedBox(width: GmSpace.s2),
        button('+ 식사', WriteRoutes.meal),
        const SizedBox(width: GmSpace.s2),
        button('+ 운동', WriteRoutes.exercise),
      ],
    );
  }
}

class _PillButton extends StatelessWidget {
  const _PillButton({required this.label, required this.onPressed});

  final String label;
  final VoidCallback onPressed;

  @override
  Widget build(BuildContext context) {
    final c = context.colors;
    return Material(
      color: c.surface,
      shape: const StadiumBorder(),
      child: InkWell(
        customBorder: const StadiumBorder(),
        onTap: onPressed,
        child: SizedBox(
          height: GmSize.minTouch,
          child: Center(
            child: Text(label, style: GmText.bodyStrong.copyWith(color: c.ink, fontSize: 14)),
          ),
        ),
      ),
    );
  }
}

class _RoundIconButton extends StatelessWidget {
  const _RoundIconButton({super.key, required this.icon, required this.label, required this.onPressed});

  final IconData icon;
  final String label;
  final VoidCallback? onPressed;

  @override
  Widget build(BuildContext context) {
    final c = context.colors;
    final enabled = onPressed != null;
    return Semantics(
      button: true,
      enabled: enabled,
      label: label,
      child: Material(
        color: enabled ? c.surface : c.surface.withValues(alpha: 0.5),
        shape: const CircleBorder(),
        child: InkWell(
          customBorder: const CircleBorder(),
          onTap: onPressed,
          child: SizedBox.square(
            dimension: GmSize.minTouch,
            child: Icon(icon, color: enabled ? c.ink : c.line),
          ),
        ),
      ),
    );
  }
}

/// 보내지 못한 기록이 있으면 위에 몇 건인지 (누르면 목록)
class _UnsentNotice extends ConsumerWidget {
  const _UnsentNotice();

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    ref.watch(outboxItemsProvider);
    final count = ref.watch(outboxSenderProvider).needsAttention(ref.watch(clockProvider)().toUtc()).length;
    if (count == 0) return const SizedBox.shrink();
    return Padding(
      padding: const EdgeInsets.only(bottom: GmSpace.s3),
      child: UnsentBanner(text: '보내지 못한 기록 $count건', onTap: () => context.push(unsentPath)),
    );
  }
}
