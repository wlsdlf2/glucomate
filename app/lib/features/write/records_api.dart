import 'package:dio/dio.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../core/api/api_client.dart';
import '../../core/api/call_api.dart';
import '../../core/clock.dart';
import 'record_forms.dart';

/// 서버가 혈당 저장 응답에 담는 안내 (수치에 따른 안내 화면용, 보상 · 판정과 상관없음)
enum SafetyNotice {
  low('LOW_GLUCOSE'),
  veryHigh('VERY_HIGH_GLUCOSE');

  const SafetyNotice(this.code);

  final String code;

  static SafetyNotice? of(Object? code) => values.where((v) => v.code == code).firstOrNull;
}

/// 고치기 · 지우기 대상 종류
enum RecordKind {
  glucose('/glucose-records'),
  meal('/meal-records'),
  exercise('/exercise-records');

  const RecordKind(this.path);

  final String path;
}

class GlucoseSaved {
  const GlucoseSaved({required this.valueMgDl, required this.measuredAt, this.safetyNotice});

  final int valueMgDl;
  final DateTime measuredAt;
  final SafetyNotice? safetyNotice;
}

class MealSaved {
  const MealSaved({this.postMealAlarmAt});

  /// 예약된 식후 알림 시각. 이미 지났으면 null
  final DateTime? postMealAlarmAt;
}

/// 기록 만들기. 같은 멱등 키로 다시 보내면 서버가 기존 기록을 돌려준다(200)
class RecordsApi {
  RecordsApi(this._dio, this._now);

  final Dio _dio;
  final DateTime Function() _now;

  /// 이 시각에 재는 혈당을 '공복'으로 제안할지 (`GET /glucose-records/fasting-suggestion`)
  Future<bool> fastingSuggested(DateTime measuredAt) => callApi(() async {
    final response = await _dio.get<Map<String, dynamic>>(
      '/glucose-records/fasting-suggestion',
      queryParameters: {'measuredAt': measuredAt.toUtc().toIso8601String()},
    );
    return response.data!['suggested'] as bool;
  });

  /// 자주 먹는 메뉴 이름, 많이 먹은 순 (`GET /favorite-menus`)
  Future<List<String>> favoriteMenus() => callApi(() async {
    final response = await _dio.get<Map<String, dynamic>>('/favorite-menus');
    return [for (final item in response.data!['items'] as List) (item as Map<String, dynamic>)['name'] as String];
  });

  Future<GlucoseSaved> createGlucose(GlucoseForm form) => callApi(() async {
    final response = await _dio.post<Map<String, dynamic>>(
      '/glucose-records',
      data: form.toRequest(recordedAt: _now()),
    );
    return _glucoseSaved(response.data!);
  });

  Future<MealSaved> createMeal(MealForm form) => callApi(() async {
    final response = await _dio.post<Map<String, dynamic>>('/meal-records', data: form.toRequest(recordedAt: _now()));
    return _mealSaved(response.data!);
  });

  Future<void> createExercise(ExerciseForm form) =>
      callApi(() => _dio.post<void>('/exercise-records', data: form.toRequest(recordedAt: _now())));

  /// 고칠 혈당 기록. 한 건 조회 API가 없어 기간 조회(그 시각 ~ +1초)에서 찾는다. 없으면(이미 지움) null
  Future<GlucoseRecord?> findGlucose(int id, DateTime measuredAt) => callApi(() async {
    final from = measuredAt.toUtc();
    final response = await _dio.get<Map<String, dynamic>>(
      '/glucose-records',
      queryParameters: {'from': from.toIso8601String(), 'to': from.add(const Duration(seconds: 1)).toIso8601String()},
    );
    final items = (response.data!['items'] as List<dynamic>).cast<Map<String, dynamic>>();
    final found = items.where((item) => item['id'] == id).firstOrNull;
    return found == null ? null : GlucoseRecord.fromJson(found);
  });

  Future<GlucoseSaved> updateGlucose(GlucoseForm form) => callApi(() async {
    final response = await _dio.patch<Map<String, dynamic>>(
      '/glucose-records/${form.recordId}',
      data: form.toUpdateRequest(),
    );
    return _glucoseSaved(response.data!);
  });

  Future<MealSaved> updateMeal(MealForm form) => callApi(() async {
    final response = await _dio.patch<Map<String, dynamic>>(
      '/meal-records/${form.recordId}',
      data: form.toUpdateRequest(),
    );
    return _mealSaved(response.data!);
  });

  Future<void> updateExercise(ExerciseForm form) =>
      callApi(() => _dio.patch<void>('/exercise-records/${form.recordId}', data: form.toUpdateRequest()));

  Future<void> deleteRecord(RecordKind kind, int id) => callApi(() => _dio.delete<void>('${kind.path}/$id'));
}

GlucoseSaved _glucoseSaved(Map<String, dynamic> body) => GlucoseSaved(
  valueMgDl: body['valueMgDl'] as int,
  measuredAt: DateTime.parse(body['measuredAt'] as String).toUtc(),
  safetyNotice: SafetyNotice.of(body['safetyNotice']),
);

MealSaved _mealSaved(Map<String, dynamic> body) {
  final alarmAt = body['postMealAlarmAt'] as String?;
  return MealSaved(postMealAlarmAt: alarmAt == null ? null : DateTime.parse(alarmAt).toUtc());
}

final recordsApiProvider = Provider<RecordsApi>((ref) => RecordsApi(ref.watch(dioProvider), ref.watch(clockProvider)));

/// 식사 적기의 자주 먹는 메뉴. 실패하면 칸을 숨기고 다시 시도하지 않는다
final favoriteMenusProvider = FutureProvider.autoDispose<List<String>>(
  (ref) => ref.watch(recordsApiProvider).favoriteMenus(),
  retry: (retryCount, error) => null,
);
