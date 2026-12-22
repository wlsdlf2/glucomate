import 'package:dio/dio.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../core/api/api_client.dart';
import '../../core/api/call_api.dart';
import 'comeback.dart';

class ComebackApi {
  ComebackApi(this._dio);

  final Dio _dio;

  Future<Comeback> get() => callApi(() async {
    final response = await _dio.get<Map<String, dynamic>>('/comeback');
    return Comeback.fromJson(response.data!);
  });

  /// 화면을 보였음 (같은 공백에는 다시 보이지 않는다)
  Future<void> checked() => callApi(() => _dio.post<void>('/comeback/check'));
}

final comebackApiProvider = Provider<ComebackApi>((ref) => ComebackApi(ref.watch(dioProvider)));

/// 못 불러오면 보이지 않을 뿐이라 다시 시도하지 않는다
final comebackProvider = FutureProvider.autoDispose<Comeback>(
  (ref) => ref.watch(comebackApiProvider).get(),
  retry: (retryCount, error) => null,
);
