import 'package:dio/dio.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../core/api/api_client.dart';
import '../../core/api/call_api.dart';
import '../../core/connectivity.dart';
import 'timeline.dart';

class TimelineApi {
  TimelineApi(this._dio);

  final Dio _dio;

  /// 사용자 타임존의 그날 기록 (`GET /timeline?date=`)
  Future<TimelineDay> day(DateTime date) => callApi(() async {
    final response = await _dio.get<Map<String, dynamic>>('/timeline', queryParameters: {'date': isoDate(date)});
    return TimelineDay.fromJson(response.data!);
  });
}

String isoDate(DateTime date) =>
    '${date.year.toString().padLeft(4, '0')}-${date.month.toString().padLeft(2, '0')}-${date.day.toString().padLeft(2, '0')}';

final timelineApiProvider = Provider<TimelineApi>((ref) => TimelineApi(ref.watch(dioProvider)));

/// 그날 타임라인. 기록을 저장 · 수정 · 삭제하면 invalidate한다.
/// 실패하면 자동으로 다시 시도하지 않고 화면의 '다시 시도'에 맡긴다 (오프라인에서 계속 요청하지 않게)
final timelineProvider = FutureProvider.autoDispose.family<TimelineDay, DateTime>(
  (ref, date) => loadOnline(ref, () => ref.watch(timelineApiProvider).day(date)),
  retry: (retryCount, error) => null,
);
