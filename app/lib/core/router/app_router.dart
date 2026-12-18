import 'package:material_ui/material_ui.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import '../../features/home/today_screen.dart';
import '../../features/insight/insight_screen.dart';
import '../../features/my/my_screen.dart';
import '../../features/records/records_screen.dart';
import '../widgets/gm_bottom_nav.dart';

/// 화면 경로. 로그인 · 동의 화면과 이동 규칙(redirect)은 로그인 기능에서 추가한다.
abstract final class Routes {
  static const today = '/today';
  static const records = '/records';
  static const insight = '/insight';
  static const my = '/my';
}

final routerProvider = Provider<GoRouter>((ref) {
  final router = GoRouter(
    initialLocation: Routes.today,
    routes: [
      StatefulShellRoute.indexedStack(
        builder: (context, state, shell) => Scaffold(
          body: shell,
          bottomNavigationBar: GmBottomNav(
            key: const Key('bottom-nav'),
            currentIndex: shell.currentIndex,
            onTap: (i) => shell.goBranch(i, initialLocation: i == shell.currentIndex),
          ),
        ),
        branches: [
          _tab(Routes.today, const TodayScreen()),
          _tab(Routes.records, const RecordsScreen()),
          _tab(Routes.insight, const InsightScreen()),
          _tab(Routes.my, const MyScreen()),
        ],
      ),
    ],
  );
  ref.onDispose(router.dispose);
  return router;
});

StatefulShellBranch _tab(String path, Widget screen) => StatefulShellBranch(
  routes: [GoRoute(path: path, builder: (context, state) => screen)],
);
