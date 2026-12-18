import 'dart:async';

import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';

import 'core/router/app_router.dart';
import 'core/theme/app_theme.dart';
import 'core/theme/gm_colors.dart';
import 'features/outbox/outbox_providers.dart';

class GlucomateApp extends ConsumerStatefulWidget {
  const GlucomateApp({super.key});

  @override
  ConsumerState<GlucomateApp> createState() => _GlucomateAppState();
}

class _GlucomateAppState extends ConsumerState<GlucomateApp> {
  late final AppLifecycleListener _lifecycle;

  @override
  void initState() {
    super.initState();
    // 앱으로 돌아오면 못 보낸 기록을 다시 보내 본다
    _lifecycle = AppLifecycleListener(onResume: () => unawaited(ref.read(outboxSenderProvider).flush()));
  }

  @override
  void dispose() {
    _lifecycle.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    // 앱 시작 · 로그인 · 네트워크 복구 때 보내기
    ref.watch(outboxAutoSendProvider);
    return MaterialApp.router(
      title: '글루코메이트',
      debugShowCheckedModeBanner: false,
      // 사용자 테마 선택(S18)은 프로필 화면 테마 기능에서 연결
      theme: buildAppTheme(GmThemeId.defaultTheme),
      routerConfig: ref.watch(routerProvider),
    );
  }
}
