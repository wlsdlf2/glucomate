import 'package:glucomate/features/outbox/outbox.dart';
import 'package:glucomate/features/outbox/outbox_store.dart';

/// 메모리 저장소 (테스트용)
class MemoryOutboxStore implements OutboxStore {
  final items = <OutboxItem>[];
  var _nextId = 1;

  /// 이 기기에서 마지막으로 로그인했던 사용자
  int? lastUser;

  @override
  Future<int?> lastUserId() async => lastUser;

  @override
  Future<void> saveLastUserId(int userId) async => lastUser = userId;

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
}
