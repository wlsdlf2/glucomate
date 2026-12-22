import 'package:dio/dio.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../core/api/api_client.dart';
import '../../core/api/call_api.dart';
import '../../core/connectivity.dart';
import 'insight.dart';

class InsightApi {
  InsightApi(this._dio);

  final Dio _dio;

  Future<List<InsightSummary>> list() => callApi(() async {
    final response = await _dio.get<Map<String, dynamic>>('/insights');
    return [for (final item in response.data!['items'] as List) InsightSummary.fromJson(item as Map<String, dynamic>)];
  });

  Future<InsightDetail> detail(int id) => callApi(() async {
    final response = await _dio.get<Map<String, dynamic>>('/insights/$id');
    return InsightDetail.fromJson(response.data!);
  });

  Future<List<InsightProgress>> progress() => callApi(() async {
    final response = await _dio.get<Map<String, dynamic>>('/insights/progress');
    return [for (final item in response.data!['items'] as List) InsightProgress.fromJson(item as Map<String, dynamic>)];
  });
}

final insightApiProvider = Provider<InsightApi>((ref) => InsightApi(ref.watch(dioProvider)));

/// 실패하면 자동으로 다시 시도하지 않고 화면의 '다시 시도'에 맡긴다
final insightListProvider = FutureProvider.autoDispose<List<InsightSummary>>(
  (ref) => loadOnline(ref, () => ref.watch(insightApiProvider).list()),
  retry: (retryCount, error) => null,
);

final insightProgressProvider = FutureProvider.autoDispose<List<InsightProgress>>(
  (ref) => loadOnline(ref, () => ref.watch(insightApiProvider).progress()),
  retry: (retryCount, error) => null,
);

final insightDetailProvider = FutureProvider.autoDispose.family<InsightDetail, int>(
  (ref, id) => loadOnline(ref, () => ref.watch(insightApiProvider).detail(id)),
  retry: (retryCount, error) => null,
);
