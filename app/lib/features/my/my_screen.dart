import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';

import '../../core/widgets/gm_button.dart';
import '../../core/widgets/gm_screen.dart';
import '../auth/auth_providers.dart';

/// S13 마이 · 설정. 지금은 로그아웃만 (설정 항목은 각 기능을 만들 때)
class MyScreen extends ConsumerWidget {
  const MyScreen({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    return GmScreen(
      key: const Key('screen-my'),
      title: '마이',
      child: Align(
        alignment: Alignment.topCenter,
        child: GmButton.secondary(
          key: const Key('sign-out'),
          label: '로그아웃',
          onPressed: () => ref.read(sessionProvider).signOut(),
        ),
      ),
    );
  }
}
