import 'package:dio/dio.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../core/api/api_client.dart';
import '../../core/api/call_api.dart';
import '../../core/connectivity.dart';
import 'medication.dart';

class MedicationApi {
  MedicationApi(this._dio);

  final Dio _dio;

  Future<List<MedicationSchedule>> schedules() => callApi(() async {
    final response = await _dio.get<Map<String, dynamic>>('/medication-schedules');
    return [
      for (final item in response.data!['items'] as List) MedicationSchedule.fromJson(item as Map<String, dynamic>),
    ];
  });

  /// 같은 시점 · 같은 내용이면 서버가 기존 일정을 돌려준다
  Future<MedicationSchedule> create(MedicationScheduleInput input) => callApi(() async {
    final response = await _dio.post<Map<String, dynamic>>('/medication-schedules', data: input.toJson());
    return MedicationSchedule.fromJson(response.data!);
  });

  Future<void> delete(int id) => callApi(() async {
    await _dio.delete<void>('/medication-schedules/$id');
  });

  /// 오늘(서버가 사용자 현지 날짜로 정함) 해당하는 시점과 체크
  Future<MedicationDay> day() => callApi(() async {
    final response = await _dio.get<Map<String, dynamic>>('/medication-logs');
    return MedicationDay.fromJson(response.data!);
  });

  /// (일정, 날짜)로 덮어쓴다. status: TAKEN · MISSED, source: HOME · MEAL_FLOW · NOTIFICATION
  Future<void> check(int scheduleId, DateTime date, String status, String source) => callApi(() async {
    await _dio.put<void>(
      '/medication-logs',
      data: {'scheduleId': scheduleId, 'date': _date(date), 'status': status, 'source': source},
    );
  });
}

String _date(DateTime d) => '${d.year}-${d.month.toString().padLeft(2, '0')}-${d.day.toString().padLeft(2, '0')}';

final medicationApiProvider = Provider<MedicationApi>((ref) => MedicationApi(ref.watch(dioProvider)));

final medicationSchedulesProvider = FutureProvider.autoDispose<List<MedicationSchedule>>(
  (ref) => loadOnline(ref, () => ref.watch(medicationApiProvider).schedules()),
  retry: (retryCount, error) => null,
);

/// 실패하면 홈 타일 · 식사 흐름 질문을 숨긴다
final medicationDayProvider = FutureProvider.autoDispose<MedicationDay>(
  (ref) => loadOnline(ref, () => ref.watch(medicationApiProvider).day()),
  retry: (retryCount, error) => null,
);
