import 'dart:async';

import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';

import 'core/router/app_router.dart';
import 'core/theme/app_theme.dart';
import 'features/notification/notification.dart';
import 'features/notification/notification_api.dart';
import 'features/notification/push.dart';
import 'features/outbox/outbox_providers.dart';
import 'features/theme/theme_controller.dart';

class GlucomateApp extends ConsumerStatefulWidget {
  const GlucomateApp({super.key});

  @override
  ConsumerState<GlucomateApp> createState() => _GlucomateAppState();
}

class _GlucomateAppState extends ConsumerState<GlucomateApp> {
  late final AppLifecycleListener _lifecycle;
  StreamSubscription<Map<String, String>>? _pushTaps;

  @override
  void initState() {
    super.initState();
    // 앱으로 돌아오면 못 보낸 기록을 다시 보내 본다
    _lifecycle = AppLifecycleListener(onResume: () => unawaited(ref.read(outboxSenderProvider).flush()));
    // 알림을 누르면 열람을 알리고(자동 빈도 조절) 그 화면으로
    _pushTaps = ref.read(pushSourceProvider).opened.listen((data) {
      final id = data['notificationId'];
      if (id != null) unawaited(ref.read(notificationApiProvider).respond(id, 'OPENED').catchError((_) {}));
      ref.read(routerProvider).go(pushRouteFor(data));
    });
  }

  @override
  void dispose() {
    _lifecycle.dispose();
    unawaited(_pushTaps?.cancel());
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    // 앱 시작 · 로그인 · 네트워크 복구 때 보내기
    ref.watch(outboxAutoSendProvider);
    // 로그인하면 프로필의 화면 테마를 불러오고, 로그아웃하면 하늘로
    ref.watch(themeLoaderProvider);
    return MaterialApp.router(
      title: '글루코메이트',
      debugShowCheckedModeBanner: false,
      theme: buildAppTheme(ref.watch(themeProvider)),
      routerConfig: ref.watch(routerProvider),
    );
  }
}
