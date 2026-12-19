import 'dart:async';

import 'package:connectivity_plus/connectivity_plus.dart';
import 'package:dio/dio.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../core/api/api_client.dart';
import '../../core/api/call_api.dart';
import '../../core/clock.dart';
import '../auth/auth_providers.dart';
import '../auth/session.dart';
import '../insight/insight_api.dart';
import '../records/timeline_api.dart';
import '../reward/wallet_api.dart';
import 'outbox.dart';
import 'outbox_sender.dart';
import 'outbox_store.dart';

final outboxStoreProvider = Provider<OutboxStore>((ref) => SqlOutboxStore());

final outboxSenderProvider = Provider<OutboxSender>((ref) {
  final Dio dio = ref.watch(dioProvider);
  final tokens = ref.watch(tokenStoreProvider);
  final clock = ref.watch(clockProvider);
  final sender = OutboxSender(
    store: ref.watch(outboxStoreProvider),
    clock: () => clock().toUtc(),
    currentUserId: () async => userIdOf((await tokens.read())?.accessToken),
    post: (kind, body) => callApi(() async => (await dio.post<Map<String, dynamic>>(kind.path, data: body)).data),
    // 큐에서 늦게 보낸 기록도 화면에 반영
    onSent: (item, response) {
      ref.invalidate(timelineProvider);
      ref.invalidate(insightProgressProvider);
      // 늦게 보낸 기록의 지급도 잔액 · 다음 저장의 안내 기준에 반영
      unawaited(refreshWalletSoon(ref.container));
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

/// 네트워크가 바뀔 때마다 (테스트에서는 빈 스트림으로 바꾼다)
final connectivityChangesProvider = Provider<Stream<void>>(
  (ref) => Connectivity().onConnectivityChanged.where((results) => !results.contains(ConnectivityResult.none)),
);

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
