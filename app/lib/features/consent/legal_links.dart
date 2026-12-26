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

final openUrlProvider = Provider<Future<void> Function(Uri)>(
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
    Widget link(String key, String label, String url) => TextButton(
      key: Key(key),
      onPressed: () => ref.read(openUrlProvider)(Uri.parse(url)),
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
