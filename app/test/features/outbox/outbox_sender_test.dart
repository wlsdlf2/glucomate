import 'dart:async';

import 'package:flutter_test/flutter_test.dart';
import 'package:glucomate/core/api/api_exception.dart';
import 'package:glucomate/features/outbox/outbox.dart';
import 'package:glucomate/features/outbox/outbox_sender.dart';

import '../../support/memory_outbox_store.dart';

ServerException server(int status, String code) => ServerException(statusCode: status, code: code, message: 'm');

void main() {
  late MemoryOutboxStore store;
  late DateTime now;
  late int? userId;
  late List<String> posted;
  late Map<String, Object> failures;
  late List<(Duration, void Function())> timers;
  late List<(OutboxItem, Map<String, dynamic>?)> sent;

  OutboxSender sender() => OutboxSender(
    store: store,
    clock: () => now,
    currentUserId: () async => userId,
    post: (kind, body) async {
      final key = body['clientRequestId'] as String;
      posted.add(key);
      final failure = failures[key];
      if (failure != null) throw failure;
      return {'id': posted.length};
    },
    schedule: (delay, callback) {
      timers.add((delay, callback));
      return Timer(const Duration(days: 365), () {});
    },
    onSent: (item, response) => sent.add((item, response)),
  );

  Future<OutboxItem> enqueue(OutboxSender s, String key) =>
      s.enqueue(OutboxKind.glucose, {'clientRequestId': key, 'valueMgDl': 100});

  setUp(() {
    // 이 기기에서 7번 사용자가 로그인했던 적이 있음 (로그인 전 · 세션 만료 사이에 넣은 기록의 주인)
    store = MemoryOutboxStore()..lastUser = 7;
    now = DateTime.utc(2026, 12, 16, 6);
    userId = 7;
    posted = [];
    failures = {};
    timers = [];
    sent = [];
  });

  test('모두 지우면(탈퇴) 못 보낸 기록이 기기에 남지 않는다', () async {
    failures['a'] = const NetworkException();
    final s = sender();
    await enqueue(s, 'a');
    await s.idle;
    expect(store.items, isNotEmpty);

    await s.clear();

    expect(store.items, isEmpty);
    expect(s.items, isEmpty);
  });

  test('보낸 뒤 결과 알림이 실패해도 그 기록을 실패로 보지 않고 뒤 기록도 이어서 보낸다 (서버는 이미 받음)', () async {
    final s = OutboxSender(
      store: store,
      clock: () => now,
      currentUserId: () async => userId,
      post: (kind, body) async {
        posted.add(body['clientRequestId'] as String);
        return {'id': posted.length};
      },
      schedule: (delay, callback) {
        timers.add((delay, callback));
        return Timer(const Duration(days: 365), () {});
      },
      onSent: (item, response) {
        if (item.clientRequestId == 'a') throw StateError('알림 실패');
      },
    );
    userId = null; // 로그인 전에 넣어 두고
    await enqueue(s, 'a');
    await enqueue(s, 'c');
    userId = 7;

    await s.flush();

    expect(posted, ['a', 'c']);
    expect(store.items, isEmpty);
    expect(timers, isEmpty);
  });

  test('이미 돌고 있는 전송이 저장 화면의 기록을 먼저 보내도 그 결과를 저장 화면에 돌려준다', () async {
    late OutboxSender s;
    Future<Map<String, dynamic>?>? submitted;
    s = OutboxSender(
      store: store,
      clock: () => now,
      currentUserId: () async => userId,
      post: (kind, body) async {
        final key = body['clientRequestId'] as String;
        posted.add(key);
        if (key == 'a') {
          // a를 보내는 사이에 다른 전송 요청(연결 복구 등)과 저장 화면의 b가 들어온다
          unawaited(s.flush());
          submitted = s.submit(OutboxKind.glucose, {'clientRequestId': 'b', 'valueMgDl': 100});
        }
        return {'id': posted.length};
      },
      schedule: (delay, callback) => Timer(const Duration(days: 365), () {}),
    );

    await enqueue(s, 'a');
    await s.idle;

    expect(posted, ['a', 'b']);
    expect(await submitted, {'id': 2});
  });

  test('넣으면 곧바로 보내고, 받았다고 하면 큐에서 지우고 결과를 알린다', () async {
    final s = sender();
    await enqueue(s, 'a');
    await s.idle;

    expect(posted, ['a']);
    expect(store.items, isEmpty);
    expect(sent.single.$2, {'id': 1});
    expect(s.items, isEmpty);
  });

  test('넣은 순서대로 보낸다', () async {
    userId = null; // 로그인 전이라 쌓이기만
    final s = sender();
    await enqueue(s, 'a');
    await enqueue(s, 'b');
    expect(posted, isEmpty);

    userId = 7;
    await s.flush();
    expect(posted, ['a', 'b']);
  });

  test('네트워크 오류면 그대로 두고 1초 뒤 다시 시도를 예약한다', () async {
    failures['a'] = const NetworkException();
    final s = sender();
    await enqueue(s, 'a');
    await s.idle;

    final item = store.items.single;
    expect(item.attempts, 1);
    expect(item.nextAttemptAt, now.add(const Duration(seconds: 1)));
    expect(timers.last.$1, const Duration(seconds: 1));
    expect(s.items.single.state, OutboxState.pending);

    failures.clear();
    now = now.add(const Duration(seconds: 1));
    timers.last.$2();
    await s.idle;
    expect(store.items, isEmpty);
  });

  test('서버가 거절한 건만 보내지 못함으로 두고 나머지는 보낸다', () async {
    userId = null;
    final s = sender();
    await enqueue(s, 'a');
    await enqueue(s, 'b');
    failures['a'] = server(400, 'VALIDATION_FAILED');
    userId = 7;
    await s.flush();

    expect(posted, ['a', 'b']);
    expect(store.items.single.clientRequestId, 'a');
    expect(store.items.single.state, OutboxState.failed);
    expect(s.failedCount, 1);
  });

  test('세션이 만료되면 멈추고 남은 건은 그대로, 다시 시작하면 처음부터 보낸다', () async {
    userId = null;
    final s = sender();
    await enqueue(s, 'a');
    await enqueue(s, 'b');
    failures['a'] = server(401, 'AUTH_TOKEN_EXPIRED');
    userId = 7;
    await s.flush();

    expect(posted, ['a']);
    expect(store.items.map((i) => i.attempts), [0, 0]);

    failures.clear();
    await s.flush();
    expect(posted, ['a', 'a', 'b']);
    expect(store.items, isEmpty);
  });

  test('동시에 여러 번 불러도 한 건을 두 번 보내지 않는다', () async {
    userId = null;
    final s = sender();
    await enqueue(s, 'a');
    await enqueue(s, 'b');
    userId = 7;

    await Future.wait([s.flush(), s.flush(), s.flush()]);
    expect(posted, ['a', 'b']);
  });

  test('다른 계정으로 로그인하면 이전 사용자의 기록은 지운다', () async {
    userId = 8;
    failures['other'] = const NetworkException(); // 보내지 못한 채 남음
    final s = sender();
    await enqueue(s, 'other');
    await s.idle;
    posted.clear();
    userId = 7;
    failures['mine'] = const NetworkException();
    await enqueue(s, 'mine');
    await s.idle;

    expect(store.items.map((i) => i.clientRequestId), ['mine']);
    expect(posted, ['mine']);
  });

  test('주인을 모르는 기록(이 기기에서 로그인한 적 없음)은 다음에 로그인한 사용자에게 넘기지 않고 지운다', () async {
    store = MemoryOutboxStore();
    userId = null;
    final s = sender();
    await enqueue(s, 'unknown');
    userId = 8;
    await s.flush();

    expect(posted, isEmpty);
    expect(store.items, isEmpty);
  });

  test('앱을 다시 켜도(새 전송기) 마지막으로 로그인했던 사용자를 기억한다', () async {
    store = MemoryOutboxStore();
    failures['before-restart'] = const NetworkException();
    final first = sender();
    await enqueue(first, 'before-restart');
    await first.idle;

    userId = null;
    final restarted = sender();
    await enqueue(restarted, 'after-restart');

    expect(store.items.map((i) => i.userId), [7, 7]);
    expect(store.lastUser, 7);
  });

  test('일시 실패(네트워크 · 5xx)면 이번 회차를 멈추고, 뒤 건은 다음 시도 때 순서대로 보낸다', () async {
    userId = null;
    final s = sender();
    await enqueue(s, 'a');
    await enqueue(s, 'b');
    failures['a'] = server(503, 'SERVICE_UNAVAILABLE');
    userId = 7;
    await s.flush();

    expect(posted, ['a']);
    expect(timers.last.$1, const Duration(seconds: 1));

    failures.clear();
    now = now.add(const Duration(seconds: 1));
    timers.last.$2();
    await s.idle;
    expect(posted, ['a', 'a', 'b']);
    expect(store.items, isEmpty);
  });

  test('ApiException이 아닌 예외도 일시 실패로 보고 다시 시도를 예약한다 (큐가 멈추지 않게)', () async {
    failures['a'] = StateError('뜻밖의 오류');
    final s = sender();
    await enqueue(s, 'a');
    await s.idle;

    expect(store.items.single.attempts, 1);
    expect(timers.last.$1, const Duration(seconds: 1));
  });

  test('로그아웃 상태에서 넣은 기록은 마지막으로 로그인했던 사용자 것으로 둔다', () async {
    failures['first'] = const NetworkException();
    final s = sender();
    await enqueue(s, 'first');
    await s.idle;
    userId = null;
    await enqueue(s, 'while-signed-out');

    expect(store.items.map((i) => i.userId), [7, 7]);
  });

  group('저장 화면에서 바로 보내기', () {
    test('보내지면 서버 응답을 돌려주고 큐에서 지운다', () async {
      final s = sender();
      final response = await s.submit(OutboxKind.glucose, {'clientRequestId': 'a', 'valueMgDl': 100});
      expect(response, {'id': 1});
      expect(store.items, isEmpty);
    });

    test('보내지 못하면(네트워크 · 세션 만료) null을 돌려주고 큐에 남긴다', () async {
      failures['a'] = const NetworkException();
      failures['b'] = server(401, 'AUTH_TOKEN_EXPIRED');
      final s = sender();
      expect(await s.submit(OutboxKind.glucose, {'clientRequestId': 'a'}), isNull);
      expect(await s.submit(OutboxKind.glucose, {'clientRequestId': 'b'}), isNull);
      expect(store.items.map((i) => i.clientRequestId), ['a', 'b']);
    });

    test('서버가 거절하면 큐에서 빼고 오류를 그대로 던진다 (화면이 고칠 수 있게)', () async {
      failures['a'] = server(400, 'VALIDATION_FAILED');
      final s = sender();
      await expectLater(
        s.submit(OutboxKind.glucose, {'clientRequestId': 'a'}),
        throwsA(isA<ServerException>().having((e) => e.code, 'code', 'VALIDATION_FAILED')),
      );
      expect(store.items, isEmpty);
      expect(s.items, isEmpty);
    });
  });

  test('보내지 못한 건을 다시 보내거나 지울 수 있다', () async {
    userId = null;
    final s = sender();
    await enqueue(s, 'a');
    await enqueue(s, 'b');
    failures['a'] = server(400, 'VALIDATION_FAILED');
    failures['b'] = server(409, 'IDEMPOTENCY_KEY_CONFLICT');
    userId = 7;
    await s.flush();
    expect(s.failedCount, 2);

    failures.remove('a');
    await s.retry(store.items.firstWhere((i) => i.clientRequestId == 'a').id);
    await s.idle;
    expect(store.items.map((i) => i.clientRequestId), ['b']);

    await s.discard(store.items.single.id);
    expect(store.items, isEmpty);
    expect(s.items, isEmpty);
  });
}
