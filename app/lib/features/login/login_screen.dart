import 'dart:async';

import 'package:flutter/foundation.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';

import '../../core/api/api_exception.dart';
import '../../core/theme/gm_colors.dart';
import '../../core/theme/gm_tokens.dart';
import '../../core/widgets/gm_button.dart';
import '../../core/widgets/gm_text_field.dart';
import '../../core/widgets/mallang.dart';
import '../../core/widgets/show_error.dart';
import '../auth/auth_providers.dart';
import '../auth/social_sign_in.dart';

/// S02 로그인. 카카오 · Google, iOS에서는 Apple도.
/// 개발 빌드에서는 개발용 로그인(`fake-{아이디}`)도 보인다.
class LoginScreen extends ConsumerStatefulWidget {
  const LoginScreen({super.key});

  @override
  ConsumerState<LoginScreen> createState() => _LoginScreenState();
}

class _LoginScreenState extends ConsumerState<LoginScreen> {
  final _devId = TextEditingController(text: 'dev1');
  var _loading = false;

  /// 로그인 중인 제공자. 그동안 다른 버튼도 누르지 못한다
  SocialProvider? _signingIn;

  /// 로그인 창 실패 안내. 아래 안내창은 버튼을 가려서 화면 안에 적는다
  String? _error;

  @override
  void dispose() {
    _devId.dispose();
    super.dispose();
  }

  Future<void> _devSignIn() async {
    final id = _devId.text.trim();
    if (id.isEmpty) return;
    setState(() => _loading = true);
    try {
      await ref.read(sessionProvider).signIn('fake-$id');
    } on ApiException catch (e) {
      if (mounted) showApiError(context, e);
    } finally {
      if (mounted) setState(() => _loading = false);
    }
  }

  Future<void> _socialSignIn(SocialProvider provider) async {
    setState(() {
      _signingIn = provider;
      _error = null;
    });
    try {
      final credential = await ref.read(socialSignInProvider).credential(provider);
      if (credential == null) return;
      try {
        await ref
            .read(sessionProvider)
            .signIn(
              credential.token,
              provider: provider.name,
              nonce: credential.nonce,
              authorizationCode: credential.authorizationCode,
            );
      } on ApiException {
        // SDK에 로그인이 남으면 다음에 계정을 고를 수 없다
        unawaited(ref.read(socialSignInProvider).signOut());
        rethrow;
      }
    } on ApiException catch (e) {
      if (mounted) showApiError(context, e);
    } catch (e) {
      // 예외에 계정 정보가 있을 수 있어 종류만 남긴다
      debugPrint('social sign in failed: ${e.runtimeType}');
      if (mounted) setState(() => _error = '로그인하지 못했어요. 다시 시도해 주세요.');
    } finally {
      if (mounted) setState(() => _signingIn = null);
    }
  }

  Widget _socialButton(SocialProvider provider, String label, Color background, Color foreground, Color? border) {
    final busy = _signingIn != null || _loading;
    return SizedBox(
      height: GmSize.button,
      child: FilledButton(
        key: Key('login-${provider.name}'),
        onPressed: busy ? null : () => _socialSignIn(provider),
        style: FilledButton.styleFrom(
          backgroundColor: background,
          foregroundColor: foreground,
          disabledBackgroundColor: background.withValues(alpha: 0.5),
          shape: StadiumBorder(side: border == null ? BorderSide.none : BorderSide(color: border, width: 1.5)),
          textStyle: GmText.button,
        ),
        child: _signingIn == provider
            ? SizedBox.square(dimension: 22, child: CircularProgressIndicator(strokeWidth: 2.5, color: foreground))
            : Text(label),
      ),
    );
  }

  @override
  Widget build(BuildContext context) {
    final c = context.colors;
    return Scaffold(
      key: const Key('screen-login'),
      // 화면이 낮거나 글자가 크면 스크롤, 아니면 버튼을 아래에 붙인다
      body: SafeArea(
        child: CustomScrollView(
          slivers: [
            SliverFillRemaining(
              hasScrollBody: false,
              child: Padding(
                padding: const EdgeInsets.all(GmSpace.s5),
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.stretch,
                  children: [
                    const SizedBox(height: 56),
                    const Center(child: Mallang()),
                    const SizedBox(height: 28),
                    Text('어떤 계정으로\n시작할까요?', style: GmText.titleXl.copyWith(color: c.ink)),
                    const SizedBox(height: GmSpace.s3),
                    Text('이름, 연락처는 받지 않아요. 기록은 이 계정에만 연결돼요.', style: GmText.body.copyWith(color: c.inkSoft)),
                    const Spacer(),
                    if (_error != null) ...[
                      Text(
                        _error!,
                        textAlign: TextAlign.center,
                        style: GmText.body.copyWith(color: c.ink),
                      ),
                      const SizedBox(height: GmSpace.s3),
                    ],
                    // 다른 소셜 로그인을 내면 iOS에는 Apple 로그인도 있어야 한다 (심사 지침 4.8). 검정은 Apple 버튼 규정
                    if (defaultTargetPlatform == TargetPlatform.iOS) ...[
                      _socialButton(SocialProvider.apple, 'Apple로 계속하기', Colors.black, Colors.white, null),
                      const SizedBox(height: GmSpace.s3),
                    ],
                    // 카카오 색은 카카오 버튼 규정의 고정값
                    _socialButton(
                      SocialProvider.kakao,
                      '카카오로 계속하기',
                      const Color(0xFFFEE500),
                      const Color(0xFF191600),
                      null,
                    ),
                    const SizedBox(height: GmSpace.s3),
                    _socialButton(
                      SocialProvider.google,
                      'Google로 계속하기',
                      c.surface,
                      c.ink,
                      c.inkSoft.withValues(alpha: 0.35),
                    ),
                    if (ref.watch(devLoginProvider)) ...[
                      const SizedBox(height: GmSpace.s5),
                      GmTextField(
                        key: const Key('dev-login-id'),
                        controller: _devId,
                        label: '개발용 아이디',
                        onSubmitted: (_) => _devSignIn(),
                      ),
                      const SizedBox(height: GmSpace.s3),
                      GmButton.secondary(
                        key: const Key('dev-login'),
                        label: '개발용으로 계속하기',
                        loading: _loading,
                        onPressed: _signingIn != null ? null : _devSignIn,
                      ),
                    ],
                  ],
                ),
              ),
            ),
          ],
        ),
      ),
    );
  }
}
