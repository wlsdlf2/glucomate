import 'dart:math' as math;

import '../../core/api/api_exception.dart';

/// 오프라인 전송 큐의 순수 규칙 (API 명세 '오프라인 동기화 규칙').
/// 새 기록은 먼저 기기에 저장하고, 서버가 받았다고 응답하면 큐에서 지운다.

enum OutboxKind {
  glucose('/glucose-records'),
  meal('/meal-records'),
  exercise('/exercise-records'),

  /// 알림 버튼의 복약 체크 (일정 · 날짜로 덮어씀)
  medication('/medication-logs', method: 'PUT');

  const OutboxKind(this.path, {this.method = 'POST'});

  final String path;
  final String method;
}

enum OutboxState {
  /// 보낼 차례를 기다림 (실패 후 재시도 예약 포함)
  pending,

  /// 서버가 거절함 (사용자가 다시 보내기 · 지우기를 고름)
  failed,
}

class OutboxItem {
  const OutboxItem({
    required this.id,
    required this.userId,
    required this.kind,
    required this.clientRequestId,
    required this.body,
    required this.createdAt,
    required this.attempts,
    required this.nextAttemptAt,
    required this.state,
    this.failureCode,
  });

  final int id;

  /// 넣은 사용자 (다른 계정으로 로그인하면 지움)
  final int userId;
  final OutboxKind kind;
  final String clientRequestId;

  /// 서버에 보낼 요청 본문 (`clientRequestId` · `recordedAt` 포함)
  final Map<String, dynamic> body;
  final DateTime createdAt;

  /// 지금까지 실패한 횟수
  final int attempts;
  final DateTime nextAttemptAt;
  final OutboxState state;
  final String? failureCode;

  static const staleAfter = Duration(days: 30);

  /// 앱을 켠 뒤 아직 로그인한 적이 없을 때 넣은 기록: 다음에 로그인한 사용자 것으로 본다
  static const unowned = 0;

  bool isStale(DateTime now) => now.difference(createdAt) > staleAfter;

  /// 보내지 못한 건을 지금 바로 보낼 차례로 되돌린다
  OutboxItem retryNow(DateTime now) => _copy(attempts: 0, nextAttemptAt: now, state: OutboxState.pending);

  OutboxItem _copy({
    required int attempts,
    required DateTime nextAttemptAt,
    required OutboxState state,
    String? failureCode,
  }) => OutboxItem(
    id: id,
    userId: userId,
    kind: kind,
    clientRequestId: clientRequestId,
    body: body,
    createdAt: createdAt,
    attempts: attempts,
    nextAttemptAt: nextAttemptAt,
    state: state,
    failureCode: failureCode,
  );
}

/// 실패한 결과의 종류
sealed class SendFailure {
  const SendFailure();
}

/// 잠시 뒤 다시 보냄
final class RetryLater extends SendFailure {
  const RetryLater();
}

/// 세션 만료 · 동의 필요: 큐 전체를 멈추고 항목은 그대로 (로그인 · 동의 뒤 보냄)
final class PauseQueue extends SendFailure {
  const PauseQueue();
}

/// 서버가 이 건을 거절함: 이 건만 보내지 못함으로, 나머지는 계속
final class Rejected extends SendFailure {
  const Rejected(this.code);

  final String code;
}

const _firstDelay = Duration(seconds: 1);
const _maxDelay = Duration(minutes: 5);

/// [failures]번 실패한 뒤 기다릴 간격: 1초 → 2초 → 4초 … 최대 5분
Duration retryDelay(int failures) {
  final exponent = math.max(0, failures - 1);
  if (exponent >= 20) return _maxDelay;
  final delay = _firstDelay * (1 << exponent);
  return delay > _maxDelay ? _maxDelay : delay;
}

SendFailure outcomeOf(ApiException error) => switch (error) {
  ServerException(statusCode: 401) => const PauseQueue(),
  ServerException(statusCode: 403, code: 'CONSENT_REQUIRED') => const PauseQueue(),
  // 응답을 읽지 못함: 서버는 저장했을 수 있음 → 같은 키로 다시 보내면 200 기존 기록
  ServerException(code: 'UNEXPECTED_RESPONSE') => const RetryLater(),
  ServerException(statusCode: 408 || 429) => const RetryLater(),
  ServerException(:final statusCode, :final code) when statusCode >= 400 && statusCode < 500 => Rejected(code),
  _ => const RetryLater(),
};

/// 실패 뒤의 항목. 큐를 멈출 때는 null (그대로 둠)
OutboxItem? afterFailure(OutboxItem item, SendFailure failure, DateTime now) => switch (failure) {
  RetryLater() => item._copy(
    attempts: item.attempts + 1,
    nextAttemptAt: now.add(retryDelay(item.attempts + 1)),
    state: OutboxState.pending,
  ),
  Rejected(:final code) => item._copy(
    attempts: item.attempts + 1,
    nextAttemptAt: item.nextAttemptAt,
    state: OutboxState.failed,
    failureCode: code,
  ),
  PauseQueue() => null,
};

int _byCreated(OutboxItem a, OutboxItem b) {
  final byTime = a.createdAt.compareTo(b.createdAt);
  return byTime != 0 ? byTime : a.id.compareTo(b.id);
}

/// 지금 보낼 건: 보내는 중이고 시각이 된 것, 넣은 순서대로
List<OutboxItem> dueItems(List<OutboxItem> items, DateTime now) =>
    items.where((i) => i.state == OutboxState.pending && !i.nextAttemptAt.isAfter(now)).toList()..sort(_byCreated);

/// 다음에 깨어날 시각 (아직 때가 안 된 보내는 중 건 중 가장 이른 것)
DateTime? nextWakeUp(List<OutboxItem> items, DateTime now) {
  DateTime? earliest;
  for (final i in items) {
    if (i.state != OutboxState.pending || !i.nextAttemptAt.isAfter(now)) continue;
    if (earliest == null || i.nextAttemptAt.isBefore(earliest)) earliest = i.nextAttemptAt;
  }
  return earliest;
}
