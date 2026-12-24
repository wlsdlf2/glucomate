import 'package:flutter_test/flutter_test.dart';
import 'package:glucomate/features/notification/alarm_actions.dart';
import 'package:glucomate/features/outbox/outbox.dart';

final _at = DateTime.utc(2026, 12, 24, 3, 30);

Map<String, String> _data(String type, [Map<String, String> more = const {}]) => {
  'type': type,
  'title': '제목',
  'body': '본문',
  'dedupKey': '$type:key',
  'notificationId': '9',
  ...more,
};

final _meal = _data('MEAL_CHECK', {'mealType': 'LUNCH', 'eatenAt': '2026-12-24T03:00:00Z'});
final _medication = _data('MEDICATION', {'scheduleId': '7', 'dedupKey': 'MEDICATION:7:2026-12-23'});

ActionRecord _record(String action, Map<String, String> data, {String? input}) =>
    outcomeOfAction(action, data, input: input, at: _at)! as ActionRecord;

void main() {
  group('알림 버튼', () {
    List<String>? labels(Map<String, String> data) => LocalAlarm.of(data)?.buttons.map((b) => b.label).toList();

    test('끼니 확인은 적게 · 보통 · 많이, 복약은 먹었어요 · 못 먹었어요, 공복은 수치 입력', () {
      expect(labels(_meal), ['적게', '보통', '많이']);
      expect(labels(_medication), ['먹었어요', '못 먹었어요']);
      expect(labels(_data('FASTING')), ['수치 입력']);
      expect(LocalAlarm.of(_data('FASTING'))!.buttons.single.needsInput, isTrue);
    });

    test('그 밖의 알림은 버튼 없이 제목 · 본문만', () {
      expect(labels(_data('POST_MEAL')), isEmpty);
      expect(LocalAlarm.of(_data('POST_MEAL'))!.title, '제목');
    });

    test('제목 · 본문이 없으면 그리지 않는다', () {
      expect(LocalAlarm.of({'type': 'FASTING'}), isNull);
    });
  });

  test('끼니 버튼은 평소 끼니 시각의 식사를 알림 출처로 만든다', () {
    final record = _record('mealMedium', _meal);

    expect(record.kind, OutboxKind.meal);
    expect(record.body, containsPair('mealType', 'LUNCH'));
    expect(record.body, containsPair('carbsLevel', 'MEDIUM'));
    expect(record.body, containsPair('eatenAt', '2026-12-24T03:00:00Z'));
    expect(record.body, containsPair('source', 'NOTIFICATION'));
    expect(record.response, 'ACTION_MEDIUM');
  });

  test('복약 버튼은 알림이 가리키는 날짜의 체크를 만든다 (자정 넘어 눌러도 그날 것)', () {
    final record = _record('missed', _medication);

    expect(record.kind, OutboxKind.medication);
    expect(record.body, containsPair('scheduleId', 7));
    expect(record.body, containsPair('date', '2026-12-23'));
    expect(record.body, containsPair('status', 'MISSED'));
    expect(record.body, containsPair('source', 'NOTIFICATION'));
    expect(record.response, 'ACTION_MISSED');
  });

  test('공복 수치 입력은 지금 시각의 공복 기록을 만든다', () {
    final record = _record('fasting', _data('FASTING'), input: ' 95 ');

    expect(record.kind, OutboxKind.glucose);
    expect(record.body, containsPair('valueMgDl', 95));
    expect(record.body, containsPair('context', 'FASTING'));
    expect(record.body, containsPair('measuredAt', '2026-12-24T03:30:00.000Z'));
    expect(record.response, 'OPENED');
  });

  test('공복 수치는 20~600만 저장한다', () {
    for (final ok in ['20', '600']) {
      expect(
        outcomeOfAction('fasting', _data('FASTING'), input: ok, at: _at),
        isA<ActionRecord>(),
        reason: ok,
      );
    }
    for (final bad in ['19', '601', 'abc', '95.5', '', null]) {
      expect(
        outcomeOfAction('fasting', _data('FASTING'), input: bad, at: _at),
        isA<ActionInvalid>(),
        reason: '$bad',
      );
    }
  });

  test('70 미만이면 안전 안내를 더한다. 안내 알림의 글에는 수치가 없다', () {
    final low = _record('fasting', _data('FASTING'), input: '69').safetyNotice!;

    expect(low.data['type'], 'LOW_NOTICE');
    expect('${low.title} ${low.body}', isNot(contains('69')));
    expect(_record('fasting', _data('FASTING'), input: '70').safetyNotice, isNull);
  });

  test('300 이상이면 안전 안내를 더한다. 안내 알림의 글에는 수치가 없다', () {
    final high = _record('fasting', _data('FASTING'), input: '300').safetyNotice!;

    expect(high.data['type'], 'HIGH_NOTICE');
    expect(high.data['value'], '300');
    expect('${high.title} ${high.body}', isNot(contains('300')));
    expect(_record('fasting', _data('FASTING'), input: '299').safetyNotice, isNull);
  });

  test('같은 알림의 같은 버튼은 같은 멱등 키를 쓴다 (두 번 눌러도 한 건)', () {
    final first = _record('mealLow', _meal).body['clientRequestId'];

    expect(_record('mealLow', _meal).body['clientRequestId'], first);
    expect(_record('mealHigh', _meal).body['clientRequestId'], isNot(first));
    // 알림 키(날짜 단위)는 사용자끼리 같을 수 있다
    expect(_record('mealLow', {..._meal, 'notificationId': '10'}).body['clientRequestId'], isNot(first));
  });

  test('복약 알림에 값이 빠졌거나 틀리면 저장하지 않고 앱에서 적으라고 알린다', () {
    for (final data in [
      _data('MEDICATION'),
      _data('MEDICATION', {'scheduleId': 'x', 'dedupKey': 'MEDICATION:x:2026-12-23'}),
      _data('MEDICATION', {'scheduleId': '7', 'dedupKey': 'MEDICATION:7'}),
    ]) {
      final outcome = outcomeOfAction('taken', data, at: _at);

      expect(outcome, isA<ActionInvalid>(), reason: '$data');
      expect((outcome! as ActionInvalid).retry.buttons, isEmpty);
    }
  });

  test('모르는 버튼은 아무것도 하지 않는다', () {
    expect(outcomeOfAction('unknown', _meal, at: _at), isNull);
  });
}
