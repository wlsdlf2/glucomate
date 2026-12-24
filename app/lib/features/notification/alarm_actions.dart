import 'package:uuid/uuid.dart';

import '../outbox/outbox.dart';
import '../write/records_api.dart';

/// 알림 버튼의 순수 규칙 (기능 명세 F-07). 알림 제목 · 본문에는 혈당 수치를 넣지 않는다.

/// 알림 버튼에서 저장할 수 있는 공복 혈당 범위 (앱을 열지 않고 판단해야 해서 앱에도 둔다). 서버 설정값
/// `glucomate.glucose.min-mg-dl` · `max-mg-dl`을 바꾸면 여기도 바꾼다. 안전 안내 기준은 [SafetyNotice]
const _minValue = 20;
const _maxValue = 600;
final _date = RegExp(r'^\d{4}-\d{2}-\d{2}$');

enum AlarmButton {
  mealLow('적게'),
  mealMedium('보통'),
  mealHigh('많이'),
  fasting('수치 입력', needsInput: true),
  taken('먹었어요'),
  missed('못 먹었어요');

  const AlarmButton(this.label, {this.needsInput = false});

  final String label;
  final bool needsInput;
}

/// 앱이 직접 그리는 알림 하나
class LocalAlarm {
  const LocalAlarm({
    required this.title,
    required this.body,
    required this.data,
    this.buttons = const [],
    this.done = false,
  });

  /// 처리한 알림을 대신하는 확인: 소리 없이 잠깐 보였다 사라진다
  final bool done;

  final String title;
  final String body;

  /// 누르면 열 화면 · 버튼 처리에 쓰는 값
  final Map<String, String> data;
  final List<AlarmButton> buttons;

  /// 같은 알림은 같은 번호 (다시 그리면 바뀜)
  int get id => int.tryParse(data['notificationId'] ?? '') ?? (data['dedupKey'] ?? data['type']).hashCode & 0x7fffffff;

  /// 서버가 보낸 data. 제목 · 본문이 없으면 그리지 않는다
  static LocalAlarm? of(Map<String, String> data) {
    final title = data['title'];
    final body = data['body'];
    if (title == null || body == null) return null;
    return LocalAlarm(
      title: title,
      body: body,
      data: data,
      buttons: switch (data['type']) {
        'MEAL_CHECK' => const [AlarmButton.mealLow, AlarmButton.mealMedium, AlarmButton.mealHigh],
        'MEDICATION' => const [AlarmButton.taken, AlarmButton.missed],
        'FASTING' => const [AlarmButton.fasting],
        _ => const [],
      },
    );
  }
}

sealed class ActionOutcome {
  const ActionOutcome();
}

/// 저장할 기록
final class ActionRecord extends ActionOutcome {
  const ActionRecord({required this.kind, required this.body, required this.response, this.safetyNotice});

  final OutboxKind kind;
  final Map<String, dynamic> body;

  /// 알림 응답 (`POST /notifications/{id}/responses`)
  final String response;

  /// 낮거나 매우 높은 수치면 앱을 열지 않아 안내 화면이 안 보이므로 알림을 한 번 더 보낸다
  final LocalAlarm? safetyNotice;
}

/// 입력이 범위 밖: 저장하지 않고 다시 묻는다
final class ActionInvalid extends ActionOutcome {
  const ActionInvalid(this.retry);

  final LocalAlarm retry;
}

/// 버튼 [actionId](= [AlarmButton.name])를 [at]에 누른 결과. 모르는 버튼이면 null
ActionOutcome? outcomeOfAction(String actionId, Map<String, String> data, {String? input, required DateTime at}) {
  final button = AlarmButton.values.where((b) => b.name == actionId).firstOrNull;
  if (button == null) return null;

  // 같은 알림의 같은 버튼은 같은 키: 두 번 눌리거나 두 곳에서 처리해도 서버에 한 건
  final key = const Uuid().v5(Namespace.url.value, 'glucomate:${data['notificationId']}:${data['dedupKey']}:$actionId');
  final now = at.toUtc().toIso8601String();

  switch (button) {
    case AlarmButton.mealLow || AlarmButton.mealMedium || AlarmButton.mealHigh:
      final level = switch (button) {
        AlarmButton.mealLow => 'LOW',
        AlarmButton.mealMedium => 'MEDIUM',
        _ => 'HIGH',
      };
      return ActionRecord(
        kind: OutboxKind.meal,
        response: 'ACTION_$level',
        body: {
          'clientRequestId': key,
          'mealType': data['mealType'],
          'eatenAt': data['eatenAt'] ?? now,
          'carbsLevel': level,
          'source': 'NOTIFICATION',
          'recordedAt': now,
        },
      );
    case AlarmButton.taken || AlarmButton.missed:
      // 알림 키 `MEDICATION:{일정}:{날짜}`
      final scheduleId = int.tryParse(data['scheduleId'] ?? '');
      final date = data['dedupKey']?.split(':').last;
      if (scheduleId == null || date == null || !_date.hasMatch(date)) {
        return ActionInvalid(LocalAlarm(title: '복약 체크를 저장하지 못했어요', body: '앱을 열어 오늘 복약에서 체크해 주세요', data: data));
      }
      final status = button == AlarmButton.taken ? 'TAKEN' : 'MISSED';
      return ActionRecord(
        kind: OutboxKind.medication,
        response: 'ACTION_$status',
        body: {
          'clientRequestId': key,
          'scheduleId': scheduleId,
          'date': date,
          'status': status,
          'source': 'NOTIFICATION',
          'recordedAt': now,
        },
      );
    case AlarmButton.fasting:
      final value = int.tryParse(input?.trim() ?? '');
      if (value == null || value < _minValue || value > _maxValue) {
        return ActionInvalid(
          LocalAlarm(
            title: '숫자를 다시 확인해 주세요',
            body: '$_minValue~$_maxValue 사이 숫자로 적어 주세요',
            data: data,
            buttons: const [AlarmButton.fasting],
          ),
        );
      }
      return ActionRecord(
        kind: OutboxKind.glucose,
        response: 'OPENED',
        body: {'clientRequestId': key, 'valueMgDl': value, 'measuredAt': now, 'context': 'FASTING', 'recordedAt': now},
        safetyNotice: _safetyAlarm(value, now),
      );
  }
}

LocalAlarm? _safetyAlarm(int value, String measuredAt) {
  final (type, title) = switch (SafetyNotice.forValue(value)) {
    SafetyNotice.low => ('LOW_NOTICE', '낮은 수치 안내'),
    SafetyNotice.veryHigh => ('HIGH_NOTICE', '높은 수치 안내'),
    null => (null, null),
  };
  if (type == null) return null;
  return LocalAlarm(
    title: title!,
    body: '눌러서 지금 할 수 있는 일을 확인해 주세요',
    data: {'type': type, 'value': '$value', 'measuredAt': measuredAt},
  );
}
