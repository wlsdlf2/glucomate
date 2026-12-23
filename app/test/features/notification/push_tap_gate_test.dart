import 'package:flutter_test/flutter_test.dart';
import 'package:glucomate/features/notification/push.dart';

void main() {
  late List<Map<String, String>> opened;
  late PushTapGate gate;

  setUp(() {
    opened = [];
    gate = PushTapGate(open: opened.add);
  });

  test('로그인 확인 전에 누른 알림은 기다렸다가 준비되면 한 번만 연다', () {
    gate.tapped({'type': 'FASTING'});
    expect(opened, isEmpty);

    gate.ready(true);
    gate.ready(true);

    expect(opened, [
      {'type': 'FASTING'},
    ]);
  });

  test('준비된 뒤에 누른 알림은 바로 연다', () {
    gate.ready(true);

    gate.tapped({'type': 'POST_MEAL'});

    expect(opened, [
      {'type': 'POST_MEAL'},
    ]);
  });

  test('기다리는 동안 여러 번 누르면 마지막 알림만 연다', () {
    gate.tapped({'type': 'FASTING'});
    gate.tapped({'type': 'POST_MEAL'});

    gate.ready(true);

    expect(opened, [
      {'type': 'POST_MEAL'},
    ]);
  });
}
