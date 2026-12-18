import 'dart:async';

import 'package:flutter_test/flutter_test.dart';
import 'package:glucomate/core/api/api_exception.dart';
import 'package:glucomate/features/outbox/outbox.dart';
import 'package:glucomate/features/outbox/outbox_sender.dart';
import 'package:glucomate/features/outbox/outbox_store.dart';

/// 메모리 저장소
class MemoryOutboxStore implements OutboxStore {
  final items = <OutboxItem>[];
  var _nextId = 1;

  @override
  Future<List<OutboxItem>> all() async => List.of(items);

  @override
  Future<OutboxItem> add(NewOutboxItem item) async {
    final saved = OutboxItem(
      id: _nextId++,
      userId: item.userId,
      kind: item.kind,
      clientRequestId: item.clientRequestId,
      body: item.body,
      createdAt: item.createdAt,
      attempts: 0,
      nextAttemptAt: item.createdAt,
      state: OutboxState.pending,
    );
    items.add(saved);
    return saved;
  }

  @override
  Future<void> update(OutboxItem item) async {
    final i = items.indexWhere((e) => e.id == item.id);
    if (i >= 0) items[i] = item;
  }

  @override
  Future<void> remove(int id) async => items.removeWhere((e) => e.id == id);

  @override
  Future<void> removeOtherUsers(int userId) async => items.removeWhere((e) => e.userId != userId);

  @override
  Future<void> adoptUnowned(int userId) async {
    for (var i = 0; i < items.length; i++) {
      final e = items[i];
      if (e.userId == OutboxItem.unowned) {
        items[i] = OutboxItem(
          id: e.id,
          userId: userId,
          kind: e.kind,
          clientRequestId: e.clientRequestId,
          body: e.body,
          createdAt: e.createdAt,
          attempts: e.attempts,
          nextAttemptAt: e.nextAttemptAt,
          state: e.state,
          failureCode: e.failureCode,
        );
      }
    }
  }
}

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
    store = MemoryOutboxStore();
    now = DateTime.utc(2026, 12, 16, 6);
    userId = 7;
    posted = [];
    failures = {};
    timers = [];
    sent = [];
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

  test('로그아웃 상태에서 넣은 기록은 마지막으로 로그인했던 사용자 것으로 둔다', () async {
    failures['first'] = const NetworkException();
    final s = sender();
    await enqueue(s, 'first');
    await s.idle;
    userId = null;
    await enqueue(s, 'while-signed-out');

    expect(store.items.map((i) => i.userId), [7, 7]);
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
