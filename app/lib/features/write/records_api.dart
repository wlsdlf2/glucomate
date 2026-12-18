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

  Future<GlucoseSaved> createGlucose(GlucoseForm form) => callApi(() async {
    final response = await _dio.post<Map<String, dynamic>>(
      '/glucose-records',
      data: form.toRequest(recordedAt: _now()),
    );
    final body = response.data!;
    return GlucoseSaved(
      valueMgDl: body['valueMgDl'] as int,
      measuredAt: DateTime.parse(body['measuredAt'] as String).toUtc(),
      safetyNotice: SafetyNotice.of(body['safetyNotice']),
    );
  });

  Future<MealSaved> createMeal(MealForm form) => callApi(() async {
    final response = await _dio.post<Map<String, dynamic>>('/meal-records', data: form.toRequest(recordedAt: _now()));
    final alarmAt = response.data!['postMealAlarmAt'] as String?;
    return MealSaved(postMealAlarmAt: alarmAt == null ? null : DateTime.parse(alarmAt).toUtc());
  });

  Future<void> createExercise(ExerciseForm form) =>
      callApi(() => _dio.post<void>('/exercise-records', data: form.toRequest(recordedAt: _now())));
}

final recordsApiProvider = Provider<RecordsApi>((ref) => RecordsApi(ref.watch(dioProvider), ref.watch(clockProvider)));
