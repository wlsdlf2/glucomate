import 'dart:async';
import 'dart:isolate';

import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';

import 'core/router/app_router.dart';
import 'core/theme/app_theme.dart';
import 'features/auth/auth_providers.dart';
import 'features/auth/session.dart';
import 'features/notification/alarm_action_handler.dart';
import 'features/notification/alarm_action_port.dart';
import 'features/notification/local_notifications.dart';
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
  late final ReceivePort _alarmActions;
  late final PushTapGate _pushGate = PushTapGate(open: _openPush);
  late final Session _session;

  @override
  void initState() {
    super.initState();
    // 앱으로 돌아오면 못 보낸 기록을 다시 보내 본다
    _lifecycle = AppLifecycleListener(onResume: () => unawaited(ref.read(outboxSenderProvider).flush()));
    _session = ref.read(sessionProvider);
    _session.addListener(_syncPushGate);
    _syncPushGate();
    _pushTaps = ref.read(pushSourceProvider).opened.listen(_pushGate.tapped);
    // 알림 버튼은 켜져 있는 앱이 받아 처리한다
    _alarmActions = listenForAlarmActions(
      (message) => unawaited(alarmActionHandler(ref.read).handle(AlarmActionEvent.fromMessage(message))),
    );
  }

  void _syncPushGate() {
    if (_session.status == SessionStatus.signedOut) {
      _pushGate.signedOut();
    } else {
      _pushGate.ready(_session.status == SessionStatus.ready);
    }
  }

  /// 알림을 누르면 열람을 알리고(자동 빈도 조절) 그 화면으로
  void _openPush(Map<String, String> data) {
    final id = data['notificationId'];
    if (id != null) unawaited(ref.read(notificationApiProvider).respond(id, 'OPENED').catchError((_) {}));
    // 세션 변화에 따른 화면 이동이 끝난 뒤에 연다
    scheduleMicrotask(() {
      if (mounted) ref.read(routerProvider).go(pushRouteFor(data), extra: noticeSavedFrom(data));
    });
  }

  @override
  void dispose() {
    _lifecycle.dispose();
    _alarmActions.close();
    _session.removeListener(_syncPushGate);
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
