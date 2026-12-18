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

/// S02 로그인. 실제 소셜 로그인(카카오 · Apple · Google)은 Phase 5.
/// 그 전에는 개발 빌드에서만 개발용 로그인(`fake-{아이디}`)을 보인다.
class LoginScreen extends ConsumerStatefulWidget {
  const LoginScreen({super.key});

  @override
  ConsumerState<LoginScreen> createState() => _LoginScreenState();
}

class _LoginScreenState extends ConsumerState<LoginScreen> {
  final _devId = TextEditingController(text: 'dev1');
  var _loading = false;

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

  @override
  Widget build(BuildContext context) {
    final c = context.colors;
    return Scaffold(
      key: const Key('screen-login'),
      body: SafeArea(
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
              if (ref.watch(devLoginProvider)) ...[
                GmTextField(
                  key: const Key('dev-login-id'),
                  controller: _devId,
                  label: '개발용 아이디',
                  onSubmitted: (_) => _devSignIn(),
                ),
                const SizedBox(height: GmSpace.s3),
                GmButton(key: const Key('dev-login'), label: '개발용으로 계속하기', loading: _loading, onPressed: _devSignIn),
              ] else
                Text(
                  '로그인은 준비 중이에요.',
                  textAlign: TextAlign.center,
                  style: GmText.body.copyWith(color: c.inkSoft),
                ),
            ],
          ),
        ),
      ),
    );
  }
}
