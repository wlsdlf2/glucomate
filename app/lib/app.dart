import 'package:material_ui/material_ui.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import 'core/router/app_router.dart';
import 'core/theme/app_theme.dart';
import 'core/theme/gm_colors.dart';

class GlucomateApp extends ConsumerWidget {
  const GlucomateApp({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    return MaterialApp.router(
      title: '글루코메이트',
      debugShowCheckedModeBanner: false,
      // 사용자 테마 선택(S18)은 프로필 화면 테마 기능에서 연결
      theme: buildAppTheme(GmThemeId.defaultTheme),
      routerConfig: ref.watch(routerProvider),
    );
  }
}
