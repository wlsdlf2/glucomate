import 'dart:async';

import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';

import '../../core/api/api_exception.dart';
import '../../core/theme/gm_colors.dart';
import '../../core/theme/gm_tokens.dart';
import '../../core/widgets/gm_button.dart';
import '../records/timeline_api.dart';
import '../reward/wallet_api.dart';

/// 기록 작성 화면 틀: 뒤로 + 제목, 스크롤되는 본문, 아래 저장 버튼 (하단 메뉴 없음)
class WriteScaffold extends StatelessWidget {
  const WriteScaffold({
    super.key,
    required this.title,
    required this.children,
    required this.onSave,
    this.saving = false,
    this.error,
    this.onDelete,
  });

  final String title;
  final List<Widget> children;

  /// null이면 저장할 수 없음
  final VoidCallback? onSave;
  final bool saving;

  /// 저장 실패 안내. 스낵바는 저장 버튼을 가려서 버튼 바로 위에 글로 보여 준다
  final String? error;

  /// 고칠 때만: 확인을 받은 뒤 지운다
  final VoidCallback? onDelete;

  @override
  Widget build(BuildContext context) {
    final c = context.colors;
    return Scaffold(
      backgroundColor: c.bg,
      body: SafeArea(
        child: Padding(
          padding: const EdgeInsets.symmetric(horizontal: GmSpace.s5),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: [
              const SizedBox(height: GmSpace.s3),
              Row(
                children: [
                  Semantics(
                    button: true,
                    label: '뒤로',
                    child: Material(
                      color: c.surface,
                      shape: const CircleBorder(),
                      child: InkWell(
                        customBorder: const CircleBorder(),
                        onTap: () => Navigator.of(context).maybePop(),
                        child: SizedBox.square(
                          dimension: GmSize.minTouch,
                          child: Icon(Icons.chevron_left, color: c.ink),
                        ),
                      ),
                    ),
                  ),
                  const SizedBox(width: GmSpace.s3),
                  Text(title, style: GmText.titleXl.copyWith(color: c.ink)),
                ],
              ),
              const SizedBox(height: GmSpace.s4),
              Expanded(child: ListView(children: children)),
              const SizedBox(height: GmSpace.s2),
              if (error != null)
                Padding(
                  padding: const EdgeInsets.only(bottom: GmSpace.s2),
                  child: Text(
                    error!,
                    key: const Key('save-error'),
                    textAlign: TextAlign.center,
                    style: GmText.bodySm.copyWith(color: c.ink),
                  ),
                ),
              GmButton(key: const Key('save'), label: '저장', onPressed: onSave, loading: saving),
              if (onDelete != null)
                TextButton(
                  key: const Key('delete'),
                  onPressed: saving
                      ? null
                      : () async {
                          // 확인을 기다리는 사이 화면이 닫혔으면 지우지 않는다
                          if (await confirmDelete(context) && context.mounted) onDelete!();
                        },
                  child: Text('기록 지우기', style: GmText.bodySm.copyWith(color: c.inkSoft)),
                )
              else
                const SizedBox(height: GmSpace.s3),
            ],
          ),
        ),
      ),
    );
  }
}

/// 작은 소제목 (예: 메뉴, 탄수화물 양)
class WriteLabel extends StatelessWidget {
  const WriteLabel(this.text, {super.key});

  final String text;

  @override
  Widget build(BuildContext context) => Padding(
    padding: const EdgeInsets.only(top: GmSpace.s4, bottom: GmSpace.s2),
    child: Text(text, style: GmText.label.copyWith(color: context.colors.inkSoft)),
  );
}

/// 흰 카드 안의 '이름 · 값 >' 줄들
class SettingsCard extends StatelessWidget {
  const SettingsCard({super.key, required this.rows});

  final List<SettingsRow> rows;

  @override
  Widget build(BuildContext context) {
    final c = context.colors;
    return Container(
      margin: const EdgeInsets.only(top: GmSpace.s3),
      padding: const EdgeInsets.symmetric(horizontal: GmSpace.s4),
      decoration: BoxDecoration(color: c.surface, borderRadius: BorderRadius.circular(GmRadius.lg)),
      child: Column(
        children: [
          for (final (i, row) in rows.indexed) ...[if (i > 0) Divider(height: 1, color: c.bg), row],
        ],
      ),
    );
  }
}

class SettingsRow extends StatelessWidget {
  const SettingsRow({super.key, required this.label, required this.value, required this.onTap, this.muted = false});

  final String label;
  final String value;
  final VoidCallback onTap;

  /// 값이 아직 없을 때(예: 메모 '선택') 흐리게
  final bool muted;

  @override
  Widget build(BuildContext context) {
    final c = context.colors;
    return InkWell(
      onTap: onTap,
      child: ConstrainedBox(
        constraints: const BoxConstraints(minHeight: 52),
        child: Row(
          children: [
            Text(label, style: GmText.body.copyWith(color: c.ink)),
            const SizedBox(width: GmSpace.s3),
            Expanded(
              child: Text(
                value,
                textAlign: TextAlign.right,
                overflow: TextOverflow.ellipsis,
                style: muted ? GmText.body.copyWith(color: c.inkSoft) : GmText.bodyStrong.copyWith(color: c.ink),
              ),
            ),
            Icon(Icons.chevron_right, color: c.inkSoft),
          ],
        ),
      ),
    );
  }
}

/// 같은 너비로 나란히 놓는 선택 칩 줄
class ChipRow extends StatelessWidget {
  const ChipRow({super.key, required this.children});

  final List<Widget> children;

  @override
  Widget build(BuildContext context) => Row(
    children: [
      for (final (i, child) in children.indexed) ...[
        if (i > 0) const SizedBox(width: GmSpace.s2),
        Expanded(child: child),
      ],
    ],
  );
}

/// 날짜 → 시각 순서로 고른다. 미래 날짜는 고를 수 없다 (미래 시각은 서버가 확인)
Future<DateTime?> pickRecordTime(BuildContext context, {required DateTime initial, required DateTime now}) async {
  final date = await showDatePicker(
    context: context,
    initialDate: initial,
    firstDate: DateTime(now.year - 1),
    lastDate: DateTime(now.year, now.month, now.day),
  );
  if (date == null || !context.mounted) return null;
  final time = await showTimePicker(context: context, initialTime: TimeOfDay.fromDateTime(initial));
  if (time == null) return null;
  return DateTime(date.year, date.month, date.day, time.hour, time.minute);
}

/// 지우기 확인. 지우면 되돌릴 수 없다
Future<bool> confirmDelete(BuildContext context) async =>
    await showDialog<bool>(
      context: context,
      builder: (context) => AlertDialog(
        title: const Text('이 기록을 지울까요?'),
        content: const Text('지운 기록은 되돌릴 수 없어요.'),
        actions: [
          TextButton(onPressed: () => Navigator.of(context).pop(false), child: const Text('취소')),
          TextButton(onPressed: () => Navigator.of(context).pop(true), child: const Text('지우기')),
        ],
      ),
    ) ??
    false;

/// 저장 실패 안내 문구: 서버가 항목별 안내를 주면 그것을, 아니면 에러 문구를. 취소는 null
String? saveErrorMessage(ApiException error) => switch (error) {
  CancelledException() => null,
  ServerException(:final fieldErrors) when fieldErrors.isNotEmpty => fieldErrors.first.message,
  _ => error.message,
};

/// 연결이 없어 기기 큐에 남겼을 때
const queuedMessage = '연결되면 보낼게요';

const savedMessage = '저장했어요';

/// 저장 뒤: 타임라인 · 홈을 다시 불러오고, 화면을 닫고, 안내를 띄운다.
/// [reward]가 별사탕 안내를 주면 '저장했어요'는 그것으로 바꾸고, 다른 안내(식후 알림 시각 등)는 끝난 뒤 이어서 띄운다
void closeAfterSave(
  BuildContext context,
  WidgetRef ref,
  String message, {
  Future<String?>? reward,
  bool queued = false,
}) {
  ref.invalidate(timelineProvider);
  final messenger = ScaffoldMessenger.of(context);
  // 기기에 남긴 기록은 보낼 때 큐가 지갑을 새로 불러온다
  if (reward == null && !queued) unawaited(refreshWalletSoon(ProviderScope.containerOf(context, listen: false)));
  Navigator.of(context).pop();
  messenger
    ..hideCurrentSnackBar()
    ..showSnackBar(SnackBar(content: Text(message)));
  reward?.then((text) {
    if (text == null) return;
    if (message == savedMessage) messenger.hideCurrentSnackBar();
    messenger.showSnackBar(SnackBar(content: Text(text)));
  });
}

/// 새 기록을 보냈을 때만 별사탕 안내를 기다린다 (고치기 · 기기에 남긴 기록은 지급이 없음)
Future<String?>? rewardFor(BuildContext context, {required bool created, required bool queued, int? baselineId}) =>
    created && !queued ? rewardAfterSave(ProviderScope.containerOf(context, listen: false), baselineId) : null;

/// 고칠 기록을 불러오는 중이거나 못 불러왔을 때. [message]가 없으면 불러오는 중
class LoadingOrMessage extends StatelessWidget {
  const LoadingOrMessage({super.key, required this.title, this.message, this.onRetry});

  final String title;
  final String? message;
  final VoidCallback? onRetry;

  @override
  Widget build(BuildContext context) {
    final c = context.colors;
    return Scaffold(
      backgroundColor: c.bg,
      appBar: AppBar(
        backgroundColor: c.bg,
        title: Text(title, style: GmText.title.copyWith(color: c.ink)),
      ),
      body: Center(
        child: message == null
            ? const CircularProgressIndicator()
            : Padding(
                padding: const EdgeInsets.all(GmSpace.s5),
                child: Column(
                  mainAxisSize: MainAxisSize.min,
                  children: [
                    Text(
                      message!,
                      textAlign: TextAlign.center,
                      style: GmText.body.copyWith(color: c.ink),
                    ),
                    if (onRetry != null) ...[
                      const SizedBox(height: GmSpace.s4),
                      GmButton.secondary(label: '다시 시도', onPressed: onRetry),
                    ],
                  ],
                ),
              ),
      ),
    );
  }
}
