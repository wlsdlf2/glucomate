import 'dart:async';
import 'dart:convert';
import 'dart:ui';

import 'package:firebase_messaging/firebase_messaging.dart';
import 'package:flutter/foundation.dart';
import 'package:flutter/widgets.dart';
import 'package:flutter_local_notifications/flutter_local_notifications.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_riverpod/misc.dart';

import '../auth/token_store.dart';
import '../outbox/outbox_providers.dart';
import 'alarm_action_handler.dart';
import 'alarm_action_port.dart';
import 'alarm_actions.dart';
import 'notification_api.dart';

/// 앱이 직접 그리는 알림 (Android). iOS는 서버의 aps.alert로 OS가 보여 주고 버튼은 아직 없다
class LocalNotifications {
  LocalNotifications._();

  static final instance = LocalNotifications._();

  final _plugin = FlutterLocalNotificationsPlugin();
  final _taps = StreamController<Map<String, String>>.broadcast();
  Future<void>? _initialized;

  static bool get _supported => defaultTargetPlatform == TargetPlatform.android;

  /// 알림 본문을 누름 (버튼 말고)
  Stream<Map<String, String>> get taps => _taps.stream;

  Future<void> initialize() => _initialized ??= _initialize();

  Future<void> _initialize() async {
    if (!_supported) return;
    await _plugin.initialize(
      settings: const InitializationSettings(android: AndroidInitializationSettings('ic_stat_mallang')),
      onDidReceiveNotificationResponse: (response) {
        final data = _decode(response.payload);
        if (data != null) _taps.add(data);
      },
      onDidReceiveBackgroundNotificationResponse: onAlarmAction,
    );
  }

  /// 앱이 꺼진 상태에서 알림을 눌러 켰으면 그 데이터
  Future<Map<String, String>?> launchData() async {
    if (!_supported) return null;
    final details = await _plugin.getNotificationAppLaunchDetails();
    return details?.didNotificationLaunchApp == true ? _decode(details!.notificationResponse?.payload) : null;
  }

  Future<void> show(LocalAlarm alarm) async {
    if (!_supported) return;
    await initialize();
    await _plugin.show(
      id: alarm.id,
      title: alarm.title,
      body: alarm.body,
      payload: jsonEncode(alarm.data),
      notificationDetails: NotificationDetails(
        android: AndroidNotificationDetails(
          'alarms',
          '기록 알림',
          importance: Importance.high,
          priority: Priority.high,
          onlyAlertOnce: alarm.done,
          silent: alarm.done,
          timeoutAfter: alarm.done ? 5000 : null,
          actions: [
            for (final button in alarm.buttons)
              AndroidNotificationAction(
                button.name,
                button.label,
                inputs: [if (button.needsInput) const AndroidNotificationActionInput(label: '혈당 (mg/dL)')],
              ),
          ],
        ),
      ),
    );
  }

  /// 로그아웃 · 탈퇴: 떠 있는 알림을 지운다
  Future<void> cancelAll() async {
    if (!_supported) return;
    await initialize();
    await _plugin.cancelAll();
  }

  static Map<String, String>? _decode(String? payload) =>
      payload == null ? null : (jsonDecode(payload) as Map<String, dynamic>).map((k, v) => MapEntry(k, '$v'));
}

/// 서버가 보낸 data 메시지를 그린다. 로그아웃한 기기에는 그리지 않는다
Future<void> showRemoteAlarm(Map<String, dynamic> data) async {
  final alarm = LocalAlarm.of(data.map((k, v) => MapEntry(k, '$v')));
  if (alarm == null || await SecureTokenStore().read() == null) return;
  await LocalNotifications.instance.show(alarm);
}

/// 앱이 뒤에 있거나 꺼졌을 때 온 메시지 (별도 isolate)
@pragma('vm:entry-point')
Future<void> onBackgroundMessage(RemoteMessage message) async {
  WidgetsFlutterBinding.ensureInitialized();
  await showRemoteAlarm(message.data);
}

/// 알림 버튼 (별도 isolate). 앱 본체가 켜져 있으면 넘기고, 아니면 여기서 저장 · 전송한다
@pragma('vm:entry-point')
Future<void> onAlarmAction(NotificationResponse response) async {
  DartPluginRegistrant.ensureInitialized();
  WidgetsFlutterBinding.ensureInitialized();
  final data = LocalNotifications._decode(response.payload);
  final actionId = response.actionId;
  if (data == null || actionId == null) return;
  final event = AlarmActionEvent(actionId: actionId, input: response.input, data: data, at: DateTime.now());
  if (await sendToRunningApp(event.toMessage())) return;

  final container = ProviderContainer();
  try {
    await alarmActionHandler(container.read).handle(event);
    await container.read(outboxSenderProvider).idle;
  } finally {
    container.dispose();
  }
}

/// 실제 큐 · API · 알림에 연결한 처리기
AlarmActionHandler alarmActionHandler(T Function<T>(ProviderListenable<T>) read) => AlarmActionHandler(
  record: (kind, body) async => read(outboxSenderProvider).enqueue(kind, body),
  respond: (id, response) => read(notificationApiProvider).respond('$id', response),
  show: LocalNotifications.instance.show,
);

/// 로그아웃할 때 떠 있는 알림 지우기 (테스트에서 바꿔 끼움)
final clearNotificationsProvider = Provider<Future<void> Function()>((ref) => LocalNotifications.instance.cancelAll);
