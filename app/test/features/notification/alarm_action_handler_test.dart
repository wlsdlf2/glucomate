import 'package:flutter_test/flutter_test.dart';
import 'package:glucomate/features/notification/alarm_action_handler.dart';
import 'package:glucomate/features/outbox/outbox.dart';

void main() {
  final records = <OutboxKind>[];
  final responses = <(int, String)>[];
  final shown = <String>[];
  final dismissed = <int>[];

  setUp(() {
    records.clear();
    responses.clear();
    shown.clear();
    dismissed.clear();
  });

  AlarmActionHandler handler({bool respondFails = false}) => AlarmActionHandler(
    record: (kind, body) async => records.add(kind),
    respond: (id, response) async {
      if (respondFails) throw Exception('offline');
      responses.add((id, response));
    },
    show: (alarm) async => shown.add(alarm.data['type']!),
    dismiss: (id) async => dismissed.add(id),
  );

  AlarmActionEvent event(String action, {String? input}) => AlarmActionEvent(
    actionId: action,
    input: input,
    data: {'type': 'FASTING', 'title': 't', 'body': 'b', 'dedupKey': 'FASTING:1', 'notificationId': '9'},
    at: DateTime.utc(2026, 12, 24),
  );

  test('버튼을 누르면 기록하고 알림에 응답한다', () async {
    await handler().handle(event('fasting', input: '100'));

    expect(records, [OutboxKind.glucose]);
    expect(responses, [(9, 'OPENED')]);
    expect(shown, isEmpty);
    // 답장한 알림은 스스로 사라지지 않는다
    expect(dismissed, [9]);
  });

  test('응답 전송이 실패해도 기록은 남고 낮은 수치 안내를 보인다', () async {
    await handler(respondFails: true).handle(event('fasting', input: '60'));

    expect(records, [OutboxKind.glucose]);
    expect(shown, ['LOW_NOTICE']);
  });

  test('범위 밖이면 저장하지 않고 다시 적으라고 알린다', () async {
    await handler().handle(event('fasting', input: '700'));

    expect(records, isEmpty);
    expect(responses, isEmpty);
    expect(shown, ['FASTING']);
    expect(dismissed, isEmpty);
  });

  test('다른 isolate에 보냈다가 되살려도 같은 내용이다', () {
    final restored = AlarmActionEvent.fromMessage(event('fasting', input: '100').toMessage());

    expect(restored.actionId, 'fasting');
    expect(restored.input, '100');
    expect(restored.data['dedupKey'], 'FASTING:1');
    expect(restored.at, DateTime.utc(2026, 12, 24));
  });
}
