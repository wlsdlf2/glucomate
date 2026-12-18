import 'package:glucomate/features/outbox/outbox.dart';
import 'package:glucomate/features/outbox/outbox_store.dart';

/// 메모리 저장소 (테스트용)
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
