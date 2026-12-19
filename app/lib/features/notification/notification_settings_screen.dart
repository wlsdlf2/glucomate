import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';

import '../../core/api/api_exception.dart';
import '../../core/theme/gm_colors.dart';
import '../../core/theme/gm_tokens.dart';
import '../../core/widgets/gm_button.dart';
import '../../core/widgets/show_error.dart';
import 'notification_api.dart';

/// 알림 설정 경로
const notificationSettingsPath = '/notification-settings';

/// 마이 › 알림 설정: 유형별 켜기 · 끄기, 자동으로 줄어든 알림 알리고 되돌리기 (기능 명세 F-07)
class NotificationSettingsScreen extends ConsumerStatefulWidget {
  const NotificationSettingsScreen({super.key});

  @override
  ConsumerState<NotificationSettingsScreen> createState() => _NotificationSettingsScreenState();
}

class _NotificationSettingsScreenState extends ConsumerState<NotificationSettingsScreen> {
  bool _busy = false;

  Future<void> _run(Future<void> Function() action) async {
    setState(() => _busy = true);
    try {
      await action();
    } on ApiException catch (e) {
      if (mounted) showApiError(context, e);
    } catch (_) {
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(const SnackBar(content: Text('알림 설정을 바꾸지 못했어요. 잠시 뒤 다시 해 주세요')));
      }
    } finally {
      // 실패해도 서버에는 반영됐을 수 있어 다시 읽는다
      if (mounted) {
        ref.invalidate(notificationSettingsProvider);
        setState(() => _busy = false);
      }
    }
  }

  @override
  Widget build(BuildContext context) {
    final c = context.colors;
    final settings = ref.watch(notificationSettingsProvider);
    return Scaffold(
      backgroundColor: c.bg,
      appBar: AppBar(
        backgroundColor: c.bg,
        title: Text('알림 설정', style: GmText.title.copyWith(color: c.ink)),
      ),
      body: settings.when(
        loading: () => const Center(child: CircularProgressIndicator()),
        error: (e, _) => Center(
          child: GmButton.secondary(label: '다시 불러오기', onPressed: () => ref.invalidate(notificationSettingsProvider)),
        ),
        data: (s) => ListView(
          padding: const EdgeInsets.all(GmSpace.s4),
          children: [
            if (s.reduced.isNotEmpty) ...[
              Container(
                padding: const EdgeInsets.all(GmSpace.s4),
                decoration: BoxDecoration(color: c.surface, borderRadius: BorderRadius.circular(GmRadius.md)),
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text('답이 없던 알림을 줄였어요', style: GmText.cardTitle.copyWith(color: c.ink)),
                    const SizedBox(height: GmSpace.s2),
                    for (final r in s.reduced) Text(r.line, style: GmText.bodySm.copyWith(color: c.inkSoft)),
                    const SizedBox(height: GmSpace.s3),
                    GmButton.secondary(
                      key: const Key('reset-frequency'),
                      label: '원래대로',
                      onPressed: _busy ? null : () => _run(() => ref.read(notificationApiProvider).resetFrequency()),
                    ),
                  ],
                ),
              ),
              const SizedBox(height: GmSpace.s4),
            ],
            for (final item in s.items)
              SwitchListTile(
                key: Key('notify-${item.type}'),
                contentPadding: EdgeInsets.zero,
                title: Text(item.label, style: GmText.body.copyWith(color: c.ink)),
                value: item.enabled,
                onChanged: _busy ? null : (on) => _run(() => ref.read(notificationApiProvider).change(item.type, on)),
              ),
            const SizedBox(height: GmSpace.s3),
            Text(
              '알림에는 질환명 · 약 이름 · 수치를 넣지 않아요. 하루에 보내는 수는 정해져 있고, 답이 없는 알림은 저절로 줄어들어요.',
              style: GmText.bodySm.copyWith(color: c.inkSoft),
            ),
          ],
        ),
      ),
    );
  }
}
