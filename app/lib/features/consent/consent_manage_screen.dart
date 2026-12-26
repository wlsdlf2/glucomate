import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';

import '../../core/api/api_exception.dart';
import '../../core/clock.dart';
import '../../core/theme/gm_colors.dart';
import '../../core/theme/gm_tokens.dart';
import '../../core/widgets/gm_button.dart';
import '../../core/widgets/show_error.dart';
import '../auth/auth_providers.dart';
import 'consent_form.dart';
import 'consent_status.dart';
import 'legal_links.dart';

/// 동의 관리 경로
const consentManagePath = '/consents';

/// 철회할 수 있는 항목. 나머지 필수 항목은 탈퇴하면 철회된다 (서버 `ConsentType.revocable`)
const _revocable = {ConsentType.sensitiveHealth, ConsentType.marketing};

/// S13 마이 › 동의 관리: 항목별 현황, 건강정보 · 소식 알림 철회와 다시 동의
class ConsentManageScreen extends ConsumerStatefulWidget {
  const ConsentManageScreen({super.key});

  @override
  ConsumerState<ConsentManageScreen> createState() => _ConsentManageScreenState();
}

class _ConsentManageScreenState extends ConsumerState<ConsentManageScreen> {
  bool _busy = false;

  Future<void> _change(ConsentType type, bool agreed) async {
    if (type == ConsentType.sensitiveHealth && !agreed && !await _confirmRevoke()) return;
    if (!mounted) return;
    setState(() => _busy = true);
    try {
      await ref.read(userApiProvider).changeConsent(type, agreed: agreed);
    } on ApiException catch (e) {
      if (mounted) showApiError(context, e);
    } finally {
      // 실패해도 서버에는 반영됐을 수 있어 다시 읽는다
      if (mounted) {
        ref.invalidate(consentStatusProvider);
        setState(() => _busy = false);
      }
    }
  }

  Future<bool> _confirmRevoke() async =>
      await showDialog<bool>(
        context: context,
        builder: (context) => AlertDialog(
          title: const Text('건강정보 동의를 철회할까요?'),
          content: const Text(
            '혈당 · 식사 · 운동 · 복약을 새로 적거나 고칠 수 없고, 기록 알림도 멈춰요.\n\n'
            '지금까지의 기록은 그대로 보고 지울 수 있어요. 기록을 모두 지우려면 탈퇴해 주세요.',
          ),
          actions: [
            TextButton(onPressed: () => Navigator.of(context).pop(false), child: const Text('그대로 두기')),
            TextButton(
              key: const Key('revoke-confirm'),
              onPressed: () => Navigator.of(context).pop(true),
              child: const Text('철회하기'),
            ),
          ],
        ),
      ) ??
      false;

  @override
  Widget build(BuildContext context) {
    final c = context.colors;
    return Scaffold(
      key: const Key('screen-consents'),
      appBar: AppBar(title: const Text('동의 관리')),
      body: ref
          .watch(consentStatusProvider)
          .when(
            loading: () => const Center(child: CircularProgressIndicator()),
            error: (e, _) => Center(
              child: Padding(
                padding: const EdgeInsets.all(GmSpace.s5),
                child: GmButton.secondary(label: '다시 불러오기', onPressed: () => ref.invalidate(consentStatusProvider)),
              ),
            ),
            data: (status) => ListView(
              padding: const EdgeInsets.all(GmSpace.s5),
              children: [
                for (final type in ConsentType.values) ...[
                  _Item(type: type, item: status.of(type), onChanged: _busy ? null : (agreed) => _change(type, agreed)),
                  const SizedBox(height: GmSpace.s2),
                ],
                const SizedBox(height: GmSpace.s2),
                Text(
                  '이용약관과 개인정보 동의는 서비스를 쓰는 데 꼭 필요해서, 철회하려면 탈퇴해야 해요.',
                  style: GmText.bodySm.copyWith(color: c.inkSoft),
                ),
                const LegalLinks(),
              ],
            ),
          ),
    );
  }
}

class _Item extends ConsumerWidget {
  const _Item({required this.type, required this.item, required this.onChanged});

  final ConsentType type;
  final ConsentItem? item;
  final ValueChanged<bool>? onChanged;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final c = context.colors;
    final agreed = item?.agreed ?? false;
    final at = agreed ? item?.agreedAt : item?.revokedAt;
    final when = at == null ? '동의 안 함' : '${_date(ref.watch(localTimeProvider)(at))} ${agreed ? '동의' : '철회'}';
    final title = Text(type.title, style: GmText.bodyStrong.copyWith(color: c.ink));
    final subtitle = Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Text(type.caption, style: GmText.bodySm.copyWith(color: c.inkSoft)),
        Text(when, style: GmText.bodySm.copyWith(color: c.inkSoft)),
      ],
    );
    return Material(
      color: c.surface,
      borderRadius: BorderRadius.circular(GmRadius.md),
      child: _revocable.contains(type)
          ? SwitchListTile(
              key: Key('manage-${type.name}'),
              title: title,
              subtitle: subtitle,
              value: agreed,
              onChanged: onChanged,
            )
          : ListTile(title: title, subtitle: subtitle),
    );
  }

  static String _date(DateTime t) =>
      '${t.year}.${t.month.toString().padLeft(2, '0')}.${t.day.toString().padLeft(2, '0')}';
}
