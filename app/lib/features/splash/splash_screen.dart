import 'package:material_ui/material_ui.dart';

import '../../core/widgets/mallang.dart';

/// 앱 시작 직후 토큰 · 동의를 확인하는 동안
class SplashScreen extends StatelessWidget {
  const SplashScreen({super.key});

  @override
  Widget build(BuildContext context) {
    return const Scaffold(
      key: Key('screen-splash'),
      body: Center(child: Mallang()),
    );
  }
}
