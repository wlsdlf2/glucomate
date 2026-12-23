import 'dart:ui';

import 'package:flutter_test/flutter_test.dart';
import 'package:glucomate/features/notification/alarm_action_port.dart';

void main() {
  tearDown(() => IsolateNameServer.removePortNameMapping(alarmActionPortName));

  const wait = Duration(milliseconds: 200);

  test('앱 본체가 켜져 있으면 본체가 처리한다 (토큰을 두 곳에서 갱신하지 않게)', () async {
    final received = <Map<String, Object?>>[];
    final port = listenForAlarmActions(received.add);
    addTearDown(port.close);

    expect(await sendToRunningApp({'actionId': 'taken'}, timeout: wait), isTrue);
    expect(received.single['actionId'], 'taken');
  });

  test('본체가 없으면 넘기지 못했다고 알린다', () async {
    expect(await sendToRunningApp({'actionId': 'taken'}, timeout: wait), isFalse);
  });

  test('등록만 남고 답이 없으면 넘기지 못한 것으로 본다', () async {
    final port = listenForAlarmActions((_) {});
    port.close();

    expect(await sendToRunningApp({'actionId': 'taken'}, timeout: wait), isFalse);
  });
}
