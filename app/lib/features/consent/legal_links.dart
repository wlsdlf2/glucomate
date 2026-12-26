import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';
import 'package:url_launcher/url_launcher.dart';

import '../../core/config/app_config.dart';
import '../../core/theme/gm_colors.dart';
import '../../core/theme/gm_tokens.dart';

/// 게시한 약관 · 처리방침 주소. 비어 있으면 (아직 게시 전) 링크를 숨긴다
final legalUrlsProvider = Provider<({String terms, String privacy})>(
  (ref) => (terms: AppConfig.termsUrl, privacy: AppConfig.privacyUrl),
);

/// 열었으면 true
final openUrlProvider = Provider<Future<bool> Function(Uri)>(
  (ref) =>
      (url) => launchUrl(url, mode: LaunchMode.externalApplication),
);

/// 약관 · 처리방침 전문 보기
class LegalLinks extends ConsumerWidget {
  const LegalLinks({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final urls = ref.watch(legalUrlsProvider);
    final c = context.colors;
    Future<void> open(String url) async {
      final messenger = ScaffoldMessenger.of(context);
      var opened = false;
      try {
        opened = await ref.read(openUrlProvider)(Uri.parse(url));
      } catch (_) {
        // 열 수 있는 앱이 없는 경우 등
      }
      if (!opened) messenger.showSnackBar(const SnackBar(content: Text('문서를 열지 못했어요. 잠시 뒤 다시 시도해 주세요.')));
    }

    Widget link(String key, String label, String url) => TextButton(
      key: Key(key),
      onPressed: () => open(url),
      child: Text(
        label,
        style: GmText.bodySm.copyWith(color: c.inkSoft, decoration: TextDecoration.underline),
      ),
    );
    return Wrap(
      alignment: WrapAlignment.center,
      children: [
        if (urls.terms.isNotEmpty) link('legal-terms', '이용약관 전문', urls.terms),
        if (urls.privacy.isNotEmpty) link('legal-privacy', '개인정보 처리방침 전문', urls.privacy),
      ],
    );
  }
}
