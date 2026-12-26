import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';
import 'package:material_ui/material_ui.dart';

import '../../core/api/api_exception.dart';
import '../../core/theme/gm_colors.dart';
import '../../core/theme/gm_tokens.dart';
import '../../core/widgets/gm_button.dart';
import '../../core/widgets/show_error.dart';
import '../auth/auth_providers.dart';
import '../my/withdraw_screen.dart';
import 'consent_form.dart';
import 'consent_status.dart';
import 'legal_links.dart';

/// S03 동의. 처음 가입할 때는 모든 항목을, 약관이 바뀌면 다시 받아야 하는 항목만 묻는다.
/// 약관 전문 링크는 게시 주소가 있을 때만 보인다.
class ConsentScreen extends ConsumerStatefulWidget {
  const ConsentScreen({super.key});

  @override
  ConsumerState<ConsentScreen> createState() => _ConsentScreenState();
}

class _ConsentScreenState extends ConsumerState<ConsentScreen> {
  Set<ConsentType> _checked = const {};
  var _loading = false;

  Future<void> _submit(ConsentForm form) async {
    setState(() => _loading = true);
    try {
      await ref.read(sessionProvider).submitConsents(form);
    } on ApiException catch (e) {
      // 그사이 받아야 할 항목이 달라졌을 수 있다
      ref.invalidate(consentStatusProvider);
      if (mounted) showApiError(context, e);
    } finally {
      if (mounted) setState(() => _loading = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      key: const Key('screen-consent'),
      body: SafeArea(
        child: ref
            .watch(consentStatusProvider)
            .when(
              skipLoadingOnRefresh: true,
              loading: () => const Center(child: CircularProgressIndicator()),
              error: (e, _) => _LoadFailed(onRetry: () => ref.invalidate(consentStatusProvider)),
              data: _content,
            ),
      ),
    );
  }

  Widget _content(ConsentStatus status) {
    final c = context.colors;
    final form = ConsentForm(_checked, status.toAsk);
    void change(ConsentForm next) => setState(() => _checked = {...next.types.where(next.isChecked)});
    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        Expanded(
          child: ListView(
            padding: const EdgeInsets.all(GmSpace.s5),
            children: [
              const SizedBox(height: GmSpace.s5),
              Text(
                status.isFirst ? '기록을 안전하게\n보관하기 위한 동의예요' : '약관이 바뀌었어요\n다시 확인해 주세요',
                style: GmText.titleXl.copyWith(color: c.ink),
              ),
              const SizedBox(height: GmSpace.s5),
              _Card(
                child: _ConsentRow(
                  key: const Key('consent-all'),
                  checked: form.allChecked,
                  title: Text('모두 동의해요', style: GmText.cardTitle.copyWith(color: c.ink)),
                  onTap: () => change(form.toggleAll()),
                ),
              ),
              const SizedBox(height: GmSpace.s3),
              _Card(
                child: Column(
                  children: [
                    for (final type in status.toAsk) ...[
                      if (type != status.toAsk.first) const Divider(),
                      _ConsentRow(
                        key: Key('consent-${type.name}'),
                        checked: form.isChecked(type),
                        title: Text(
                          '[${type.required ? '필수' : '선택'}] ${type.title}',
                          style: GmText.body.copyWith(color: c.ink),
                        ),
                        caption: type.caption,
                        onTap: () => change(form.toggle(type)),
                      ),
                    ],
                  ],
                ),
              ),
              const SizedBox(height: GmSpace.s3),
              Container(
                padding: const EdgeInsets.all(GmSpace.s4),
                decoration: BoxDecoration(color: c.primaryTint, borderRadius: BorderRadius.circular(GmRadius.md)),
                child: Text(
                  '혈당 · 식사 · 복약 기록은 건강정보라서 따로 동의를 받아요. '
                  '동의를 철회하면 기록 기능을 쓸 수 없고, 탈퇴하면 바로 삭제돼요.',
                  style: GmText.body.copyWith(color: c.ink),
                ),
              ),
              const LegalLinks(),
            ],
          ),
        ),
        Padding(
          padding: const EdgeInsets.fromLTRB(GmSpace.s5, 0, GmSpace.s5, GmSpace.s5),
          child: GmButton(
            key: const Key('consent-submit'),
            label: '동의하고 계속',
            loading: _loading,
            onPressed: form.canSubmit ? () => _submit(form) : null,
          ),
        ),
        if (!status.isFirst)
          Row(
            mainAxisAlignment: MainAxisAlignment.center,
            children: [
              TextButton(
                key: const Key('consent-sign-out'),
                onPressed: () => ref.read(sessionProvider).signOut(),
                child: const Text('로그아웃'),
              ),
              TextButton(
                key: const Key('consent-withdraw'),
                onPressed: () => context.push(withdrawPath),
                child: const Text('탈퇴'),
              ),
            ],
          ),
      ],
    );
  }
}

class _LoadFailed extends ConsumerWidget {
  const _LoadFailed({required this.onRetry});

  final VoidCallback onRetry;

  @override
  Widget build(BuildContext context, WidgetRef ref) => Padding(
    padding: const EdgeInsets.all(GmSpace.s5),
    child: Column(
      mainAxisAlignment: MainAxisAlignment.center,
      children: [
        Text('동의 현황을 불러오지 못했어요', style: GmText.body.copyWith(color: context.colors.ink)),
        const SizedBox(height: GmSpace.s4),
        GmButton.secondary(label: '다시 불러오기', onPressed: onRetry),
        TextButton(onPressed: () => ref.read(sessionProvider).signOut(), child: const Text('로그아웃')),
      ],
    ),
  );
}

class _Card extends StatelessWidget {
  const _Card({required this.child});

  final Widget child;

  @override
  Widget build(BuildContext context) => Container(
    padding: const EdgeInsets.symmetric(horizontal: GmSpace.s4),
    decoration: BoxDecoration(color: context.colors.surface, borderRadius: BorderRadius.circular(GmRadius.lg)),
    child: child,
  );
}

class _ConsentRow extends StatelessWidget {
  const _ConsentRow({super.key, required this.checked, required this.title, required this.onTap, this.caption});

  final bool checked;
  final Widget title;
  final String? caption;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    final c = context.colors;
    return Semantics(
      checked: checked,
      child: InkWell(
        onTap: onTap,
        child: ConstrainedBox(
          constraints: const BoxConstraints(minHeight: 56),
          child: Padding(
            padding: const EdgeInsets.symmetric(vertical: GmSpace.s3),
            child: Row(
              children: [
                _CheckCircle(checked: checked),
                const SizedBox(width: GmSpace.s4),
                Expanded(
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      title,
                      if (caption != null) Text(caption!, style: GmText.bodySm.copyWith(color: c.inkSoft)),
                    ],
                  ),
                ),
              ],
            ),
          ),
        ),
      ),
    );
  }
}

class _CheckCircle extends StatelessWidget {
  const _CheckCircle({required this.checked});

  final bool checked;

  @override
  Widget build(BuildContext context) {
    final c = context.colors;
    return Container(
      width: 26,
      height: 26,
      decoration: BoxDecoration(
        shape: BoxShape.circle,
        color: checked ? c.primary : c.surface,
        border: checked ? null : Border.all(color: c.line, width: 2.5),
      ),
      child: checked ? Icon(Icons.check_rounded, size: 18, color: c.onPrimary) : null,
    );
  }
}
