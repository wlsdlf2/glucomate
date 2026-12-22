import 'package:dio/dio.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../core/api/api_client.dart';
import '../../core/api/call_api.dart';
import '../../core/connectivity.dart';
import 'dashboard.dart';

class DashboardApi {
  DashboardApi(this._dio);

  final Dio _dio;

  Future<DashboardSummary> summary(DashboardPeriod period) => callApi(() async {
    final response = await _dio.get<Map<String, dynamic>>(
      '/dashboard/summary',
      queryParameters: {'period': period.name},
    );
    return DashboardSummary.fromJson(response.data!);
  });
}

final dashboardApiProvider = Provider<DashboardApi>((ref) => DashboardApi(ref.watch(dioProvider)));

final dashboardProvider = FutureProvider.autoDispose.family<DashboardSummary, DashboardPeriod>(
  (ref, period) => loadOnline(ref, () => ref.watch(dashboardApiProvider).summary(period)),
  retry: (retryCount, error) => null,
);
