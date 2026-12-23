import 'dart:isolate';
import 'dart:ui';

/// 알림 버튼은 별도 isolate에서 온다. 거기서 앱 본체와 동시에 토큰을 갱신하면 서버가 Refresh 재사용으로 보고 모든 세션을 끊으므로,
/// 본체가 켜져 있으면 본체에 넘긴다.
const alarmActionPortName = 'glucomate.alarm-actions';

/// 앱 본체에서 한 번. 끝낼 때 반환한 포트를 닫는다
ReceivePort listenForAlarmActions(void Function(Map<String, Object?> message) onMessage) {
  final port = ReceivePort();
  IsolateNameServer.removePortNameMapping(alarmActionPortName);
  IsolateNameServer.registerPortWithName(port.sendPort, alarmActionPortName);
  port.listen((event) {
    final [reply as SendPort, message as Map] = event as List;
    reply.send(true);
    onMessage(message.cast<String, Object?>());
  });
  return port;
}

/// 본체가 받았으면 true. 없거나 답이 없으면 false
Future<bool> sendToRunningApp(Map<String, Object?> message, {Duration timeout = const Duration(seconds: 3)}) async {
  final target = IsolateNameServer.lookupPortByName(alarmActionPortName);
  if (target == null) return false;
  final reply = ReceivePort();
  try {
    target.send([reply.sendPort, message]);
    return await reply.first.timeout(timeout, onTimeout: () => false) == true;
  } finally {
    reply.close();
  }
}
