import 'package:material_ui/material_ui.dart';

import '../../core/widgets/gm_screen.dart';

/// 기록 작성 화면 경로 (하단 메뉴 없이 위에 열린다)
abstract final class WriteRoutes {
  static const glucose = '/write/glucose';
  static const meal = '/write/meal';
  static const exercise = '/write/exercise';
}

/// D단계에서 기록 작성 화면으로 바뀐다
class WritePlaceholderScreen extends StatelessWidget {
  const WritePlaceholderScreen({super.key, required this.title});

  final String title;

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      body: GmScreen(title: title, child: const SizedBox.shrink()),
    );
  }
}
