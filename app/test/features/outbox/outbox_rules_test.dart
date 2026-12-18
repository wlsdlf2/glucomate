import 'package:flutter_test/flutter_test.dart';
import 'package:glucomate/core/api/api_exception.dart';
import 'package:glucomate/features/outbox/outbox.dart';

final _now = DateTime.utc(2026, 12, 16, 6);

OutboxItem item({
  int id = 1,
  int attempts = 0,
  OutboxState state = OutboxState.pending,
  DateTime? createdAt,
  DateTime? nextAttemptAt,
}) => OutboxItem(
  id: id,
  userId: 7,
  kind: OutboxKind.glucose,
  clientRequestId: 'key-$id',
  body: const {'valueMgDl': 100},
  createdAt: createdAt ?? _now.subtract(const Duration(minutes: 1)),
  attempts: attempts,
  nextAttemptAt: nextAttemptAt ?? _now,
  state: state,
);

ServerException server(int status, [String code = 'X']) =>
    ServerException(statusCode: status, code: code, message: 'm');

void main() {
  group('재시도 간격: 1초에서 두 배씩, 최대 5분', () {
    test('실패 횟수별 간격', () {
      expect(retryDelay(1), const Duration(seconds: 1));
      expect(retryDelay(2), const Duration(seconds: 2));
      expect(retryDelay(3), const Duration(seconds: 4));
      expect(retryDelay(9), const Duration(seconds: 256));
      expect(retryDelay(10), const Duration(minutes: 5));
      expect(retryDelay(60), const Duration(minutes: 5));
    });
  });

  group('보낸 결과 나누기', () {
    test('네트워크 오류 · 취소 · 5xx · 408 · 429는 다시 시도', () {
      for (final error in [
        const NetworkException(),
        const CancelledException(),
        server(500),
        server(503),
        server(408),
        server(429),
      ]) {
        expect(outcomeOf(error), isA<RetryLater>(), reason: '$error');
      }
    });

    test('세션 만료(401)와 동의 필요(403 CONSENT_REQUIRED)는 큐를 멈춘다', () {
      expect(outcomeOf(server(401, 'AUTH_TOKEN_EXPIRED')), isA<PauseQueue>());
      expect(outcomeOf(server(403, 'CONSENT_REQUIRED')), isA<PauseQueue>());
    });

    test('나머지 4xx(검증 오류, 멱등 키 충돌 등)는 그 건만 거절', () {
      expect(
        outcomeOf(server(400, 'VALIDATION_FAILED')),
        isA<Rejected>().having((r) => r.code, 'code', 'VALIDATION_FAILED'),
      );
      expect(outcomeOf(server(409, 'IDEMPOTENCY_KEY_CONFLICT')), isA<Rejected>());
      expect(outcomeOf(server(403, 'FORBIDDEN')), isA<Rejected>());
    });

    test('응답 형식을 읽지 못한 경우는 서버가 받았을 수 있어 다시 시도 (같은 키라 중복 저장 안 됨)', () {
      expect(outcomeOf(ServerException.unexpectedResponse()), isA<RetryLater>());
    });
  });

  group('결과에 따른 항목 상태', () {
    test('다시 시도: 시도 횟수를 늘리고 다음 시각을 간격만큼 뒤로', () {
      final next = afterFailure(item(attempts: 2), const RetryLater(), _now)!;
      expect(next.attempts, 3);
      expect(next.nextAttemptAt, _now.add(const Duration(seconds: 4)));
      expect(next.state, OutboxState.pending);
    });

    test('거절: 보내지 못함으로 바꾸고 코드를 남긴다', () {
      final next = afterFailure(item(), const Rejected('VALIDATION_FAILED'), _now)!;
      expect(next.state, OutboxState.failed);
      expect(next.failureCode, 'VALIDATION_FAILED');
    });

    test('멈춤: 항목은 그대로 둔다 (로그인 뒤 그대로 보냄)', () {
      expect(afterFailure(item(attempts: 2), const PauseQueue(), _now), isNull);
    });

    test('다시 보내기: 보내지 못한 건을 지금 바로 보낼 차례로 되돌린다', () {
      final retried = item(state: OutboxState.failed, attempts: 4).retryNow(_now);
      expect(retried.state, OutboxState.pending);
      expect(retried.attempts, 0);
      expect(retried.nextAttemptAt, _now);
      expect(retried.failureCode, isNull);
    });
  });

  group('보낼 차례', () {
    test('보내는 중이고 시각이 된 건만, 넣은 순서대로. 보내지 못한 건은 건너뛴다', () {
      final items = [
        item(id: 3, createdAt: _now.subtract(const Duration(minutes: 1))),
        item(id: 1, createdAt: _now.subtract(const Duration(minutes: 3))),
        item(id: 2, createdAt: _now.subtract(const Duration(minutes: 2)), state: OutboxState.failed),
        item(
          id: 4,
          createdAt: _now.subtract(const Duration(minutes: 4)),
          nextAttemptAt: _now.add(const Duration(seconds: 1)),
        ),
      ];
      expect(dueItems(items, _now).map((i) => i.id), [1, 3]);
    });

    test('다음으로 깨어날 시각: 아직 때가 안 된 보내는 중 건 중 가장 이른 시각', () {
      final items = [
        item(id: 1, nextAttemptAt: _now.add(const Duration(seconds: 8))),
        item(id: 2, nextAttemptAt: _now.add(const Duration(seconds: 2))),
        item(id: 3, state: OutboxState.failed, nextAttemptAt: _now.add(const Duration(seconds: 1))),
      ];
      expect(nextWakeUp(items, _now), _now.add(const Duration(seconds: 2)));
      expect(nextWakeUp([item(id: 3, state: OutboxState.failed)], _now), isNull);
    });
  });

  group('오래된 기록', () {
    test('넣은 지 30일이 넘으면 오래됨 (30일 정각은 아님)', () {
      expect(item(createdAt: _now.subtract(const Duration(days: 30))).isStale(_now), isFalse);
      expect(item(createdAt: _now.subtract(const Duration(days: 30, seconds: 1))).isStale(_now), isTrue);
    });
  });
}
