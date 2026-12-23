import 'dart:async';

import 'package:dio/dio.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../core/api/api_client.dart';
import '../../core/api/call_api.dart';
import '../../core/clock.dart';
import '../../core/connectivity.dart';
import '../auth/auth_providers.dart';
import '../auth/session.dart';
import '../insight/insight_api.dart';
import '../medication/medication_api.dart';
import '../records/timeline_api.dart';
import '../reward/wallet_api.dart';
import 'outbox.dart';
import 'outbox_sender.dart';
import 'outbox_store.dart';

/// 큐의 한 건을 서버에 보낸다. 복약 체크는 (일정, 날짜)로 덮어쓰는 PUT
Future<Map<String, dynamic>?> sendOutbox(Dio dio, OutboxKind kind, Map<String, dynamic> body) => callApi(
  () async => (await dio.request<Map<String, dynamic>>(
    kind.path,
    data: body,
    options: Options(method: kind.method),
  )).data,
);

final outboxStoreProvider = Provider<OutboxStore>((ref) => SqlOutboxStore());

final outboxSenderProvider = Provider<OutboxSender>((ref) {
  final Dio dio = ref.watch(dioProvider);
  final tokens = ref.watch(tokenStoreProvider);
  final clock = ref.watch(clockProvider);
  final sender = OutboxSender(
    store: ref.watch(outboxStoreProvider),
    clock: () => clock().toUtc(),
    currentUserId: () async => userIdOf((await tokens.read())?.accessToken),
    post: (kind, body) => sendOutbox(dio, kind, body),
    // 큐에서 늦게 보낸 기록도 화면에 반영
    onSent: (item, response) {
      ref.invalidate(timelineProvider);
      // 알림 버튼의 복약 체크가 홈 카드에 보이게
      ref.invalidate(medicationDayProvider);
      ref.invalidate(insightProgressProvider);
      // 늦게 보낸 기록의 지급도 잔액 · 다음 저장의 안내 기준에 반영
      // 알림 버튼 처리 isolate는 기다리는 동안 컨테이너가 닫힌다
      unawaited(refreshWalletSoon(ref.container).catchError((Object _) {}));
    },
  );
  ref.onDispose(sender.dispose);
  return sender;
});

/// 지금 사용자의 못 보낸 기록. 큐가 바뀌면 다시 읽는다
final outboxItemsProvider = Provider<List<OutboxItem>>((ref) {
  final sender = ref.watch(outboxSenderProvider);
  void changed() => ref.invalidateSelf();
  sender.addListener(changed);
  ref.onDispose(() => sender.removeListener(changed));
  return sender.items;
});

/// 앱 시작 · 로그인 · 네트워크 복구 때 큐를 보낸다. 앱 루트에서 watch
final outboxAutoSendProvider = Provider<void>((ref) {
  final sender = ref.watch(outboxSenderProvider);
  final session = ref.watch(sessionProvider);
  void onSession() {
    if (session.status == SessionStatus.ready) unawaited(sender.flush());
  }

  session.addListener(onSession);
  onSession();
  final subscription = ref.watch(connectivityChangesProvider).listen((_) => unawaited(sender.flush()));
  ref.onDispose(() {
    session.removeListener(onSession);
    subscription.cancel();
  });
});
