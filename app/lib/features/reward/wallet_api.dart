import 'dart:async';

import 'package:dio/dio.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../core/api/api_client.dart';
import '../../core/api/call_api.dart';
import '../../core/connectivity.dart';
import 'wallet.dart';

class WalletApi {
  WalletApi(this._dio);

  final Dio _dio;

  Future<Wallet> wallet() => callApi(() async {
    final response = await _dio.get<Map<String, dynamic>>('/wallet');
    return Wallet.fromJson(response.data!);
  });

  /// 별사탕 내역 한 쪽 (최근 순)
  Future<LedgerPage> ledger({String? cursor}) => callApi(() async {
    final response = await _dio.get<Map<String, dynamic>>('/reward-ledger', queryParameters: {'cursor': ?cursor});
    return LedgerPage.fromJson(response.data!);
  });
}

final walletApiProvider = Provider<WalletApi>((ref) => WalletApi(ref.watch(dioProvider)));

/// 화면을 오가도 남겨 둔다: 저장 직전에 본 마지막 지급이 저장 뒤 새 지급을 가려내는 기준
final walletProvider = FutureProvider<Wallet>(
  (ref) => loadOnline(ref, () => ref.watch(walletApiProvider).wallet()),
  retry: (retryCount, error) => null,
);

/// 별사탕 내역 첫 쪽
final ledgerProvider = FutureProvider.autoDispose<LedgerPage>(
  (ref) => loadOnline(ref, () => ref.watch(walletApiProvider).ledger()),
  retry: (retryCount, error) => null,
);

/// 지갑을 다시 보기 전에 기다리는 방법 (테스트에서는 기다리지 않는다)
final rewardSleepProvider = Provider<Future<void> Function(Duration)>((ref) => Future<void>.delayed);

/// 저장 직전: 지금까지 본 마지막 지급 id. 지갑을 아직 못 불러왔으면 null (안내 생략)
int? rewardBaseline(WidgetRef ref) => ref.read(walletProvider).value?.newestId;

/// 안내 없이 끝나는 저장(수치 안내 · 고치기 · 큐에서 늦게 보낸 기록) 뒤: 서버가 지급을 마칠 만큼 기다렸다가 지갑을 새로 불러온다.
/// 캐시가 옛 지갑이면 다음 저장의 안내에 이전 지급이 섞이기 때문 (PR #75 리뷰)
Future<void> refreshWalletSoon(ProviderContainer container) async {
  await container.read(rewardSleepProvider)(rewardPollDelay * rewardPollAttempts);
  unawaited(container.refresh(walletProvider.future).then<void>((_) {}, onError: (Object _) {}));
}

/// 저장 뒤: 새 지급을 기다려 안내 문구를 주고 잔액을 새로 불러온다.
/// 저장 화면이 닫힌 뒤에도 돌아야 해서 화면의 ref가 아니라 [container]를 쓴다
Future<String?> rewardAfterSave(ProviderContainer container, int? baselineId) async {
  if (baselineId == null) return null;
  final text = await watchReward(
    container.read(walletApiProvider).wallet,
    baselineId: baselineId,
    sleep: container.read(rewardSleepProvider),
  );
  unawaited(container.refresh(walletProvider.future).then<void>((_) {}, onError: (Object _) {}));
  return text;
}
