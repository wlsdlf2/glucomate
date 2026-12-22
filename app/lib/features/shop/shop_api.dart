import 'package:dio/dio.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../core/api/api_client.dart';
import '../../core/api/call_api.dart';
import '../../core/connectivity.dart';
import 'room.dart';

class ShopApi {
  ShopApi(this._dio);

  final Dio _dio;

  Future<List<ShopItem>> items() => callApi(() async {
    final response = await _dio.get<Map<String, dynamic>>('/shop/items');
    return [for (final i in (response.data!['items'] as List).cast<Map<String, dynamic>>()) ShopItem.fromJson(i)];
  });

  /// 사고 남은 잔액. 같은 요청 ID로 다시 보내도 두 번 빼지 않는다
  Future<int> purchase(String itemCode, String clientRequestId) => callApi(() async {
    final response = await _dio.post<Map<String, dynamic>>(
      '/shop/purchases',
      data: {'itemCode': itemCode, 'clientRequestId': clientRequestId},
    );
    return response.data!['balance'] as int;
  });

  Future<RoomState> room() => callApi(() async {
    final response = await _dio.get<Map<String, dynamic>>('/room');
    return RoomState.fromJson(response.data!);
  });

  Future<void> place(String slot, String itemCode) =>
      callApi(() => _dio.put<void>('/room/placements/$slot', data: {'itemCode': itemCode}));

  Future<void> clear(String slot) => callApi(() => _dio.delete<void>('/room/placements/$slot'));
}

final shopApiProvider = Provider<ShopApi>((ref) => ShopApi(ref.watch(dioProvider)));

/// 아이템별로 아직 끝나지 않은 구매의 clientRequestId (상점을 다시 열어도 같은 키로 다시 보낸다)
final purchaseKeysProvider = Provider<Map<String, String>>((ref) => {});

final shopItemsProvider = FutureProvider.autoDispose<List<ShopItem>>(
  (ref) => loadOnline(ref, () => ref.watch(shopApiProvider).items()),
  retry: (retryCount, error) => null,
);

/// 홈 · 방 꾸미기가 함께 본다
final roomProvider = FutureProvider<RoomState>(
  (ref) => loadOnline(ref, () => ref.watch(shopApiProvider).room()),
  retry: (retryCount, error) => null,
);
