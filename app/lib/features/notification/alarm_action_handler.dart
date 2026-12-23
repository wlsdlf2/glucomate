import '../outbox/outbox.dart';
import 'alarm_actions.dart';

/// 누른 버튼 하나. 알림 처리 isolate에서 앱 본체로 넘길 수 있게 단순한 값만 담는다
class AlarmActionEvent {
  const AlarmActionEvent({required this.actionId, required this.data, required this.at, this.input});

  factory AlarmActionEvent.fromMessage(Map<String, Object?> message) => AlarmActionEvent(
    actionId: message['actionId']! as String,
    input: message['input'] as String?,
    data: (message['data']! as Map).cast<String, String>(),
    at: DateTime.parse(message['at']! as String),
  );

  final String actionId;
  final String? input;
  final Map<String, String> data;
  final DateTime at;

  Map<String, Object?> toMessage() => {
    'actionId': actionId,
    'input': input,
    'data': data,
    'at': at.toUtc().toIso8601String(),
  };
}

/// 버튼 → 기록 큐 → 알림 응답 · 안내
class AlarmActionHandler {
  AlarmActionHandler({required this._record, required this._respond, required this._show});

  final Future<void> Function(OutboxKind kind, Map<String, dynamic> body) _record;
  final Future<void> Function(int notificationId, String response) _respond;
  final Future<void> Function(LocalAlarm alarm) _show;

  Future<void> handle(AlarmActionEvent event) async {
    switch (outcomeOfAction(event.actionId, event.data, input: event.input, at: event.at)) {
      case ActionRecord(:final kind, :final body, :final response, :final safetyNotice):
        await _record(kind, body);
        // 답장(수치 입력)한 알림은 Android가 지우게 두지 않아 같은 번호의 확인으로 바꾼다. 수치는 다시 보이지 않는다
        if (event.input != null) {
          await _show(
            LocalAlarm(
              title: '공복 혈당을 적어 뒀어요',
              body: '기록에서 볼 수 있어요',
              data: {'type': 'DONE', 'notificationId': ?event.data['notificationId']},
              done: true,
            ),
          );
        }
        // 안내는 응답 전송(네트워크)을 기다리지 않는다
        if (safetyNotice != null) await _show(safetyNotice);
        final id = int.tryParse(event.data['notificationId'] ?? '');
        if (id == null) return;
        try {
          await _respond(id, response);
        } catch (_) {
          // 응답은 빈도 조절용이라 못 보내도 기록에는 영향이 없다
        }
      case ActionInvalid(:final retry):
        await _show(retry);
      case null:
        break;
    }
  }
}
