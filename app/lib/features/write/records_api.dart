import 'package:dio/dio.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../core/api/api_client.dart';
import '../../core/api/call_api.dart';
import '../../core/clock.dart';
import '../outbox/outbox.dart';
import '../outbox/outbox_providers.dart';
import '../outbox/outbox_sender.dart';
import 'record_forms.dart';

/// 서버가 혈당 저장 응답에 담는 안내 (수치에 따른 안내 화면용, 보상 · 판정과 상관없음)
enum SafetyNotice {
  low('LOW_GLUCOSE'),
  veryHigh('VERY_HIGH_GLUCOSE');

  const SafetyNotice(this.code);

  final String code;

  static SafetyNotice? of(Object? code) => values.where((v) => v.code == code).firstOrNull;

  /// 서버 `glucomate.safety.*`와 같은 기준 (의료 검토 대상). 오프라인으로 저장해도 안내는 바로 보여 준다
  static const lowThreshold = 70;
  static const highThreshold = 300;

  static SafetyNotice? forValue(int valueMgDl) => valueMgDl < lowThreshold
      ? low
      : valueMgDl >= highThreshold
      ? veryHigh
      : null;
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
  const GlucoseSaved({required this.valueMgDl, required this.measuredAt, this.safetyNotice, this.queued = false});

  final int valueMgDl;
  final DateTime measuredAt;
  final SafetyNotice? safetyNotice;

  /// 아직 보내지 못해 기기 큐에 있음 (연결되면 보냄)
  final bool queued;
}

class MealSaved {
  const MealSaved({this.postMealAlarmAt, this.queued = false});

  /// 예약된 식후 알림 시각. 이미 지났거나 아직 보내지 못했으면 null
  final DateTime? postMealAlarmAt;
  final bool queued;
}

class ExerciseSaved {
  const ExerciseSaved({this.queued = false});

  final bool queued;
}

/// 기록 만들기. 같은 멱등 키로 다시 보내면 서버가 기존 기록을 돌려준다(200)
/// 새 기록은 [OutboxSender]를 거친다: 기기 큐에 넣고 바로 보내 보고, 못 보내면 큐에 남긴다 (API 명세 '오프라인 동기화 규칙').
/// 고치기 · 지우기는 온라인에서만
class RecordsApi {
  RecordsApi(this._dio, this._now, [this._outbox]);

  final Dio _dio;
  final DateTime Function() _now;
  final OutboxSender? _outbox;

  /// 큐가 없으면(테스트) 바로 보낸다. 못 보내 큐에 남으면 null
  Future<Map<String, dynamic>?> _submit(OutboxKind kind, Map<String, dynamic> body) {
    final outbox = _outbox;
    if (outbox != null) return outbox.submit(kind, body);
    return callApi(() async => (await _dio.post<Map<String, dynamic>>(kind.path, data: body)).data);
  }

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
  Future<GlucoseSaved> createGlucose(GlucoseForm form) async {
    final response = await _submit(OutboxKind.glucose, Map<String, dynamic>.of(form.toRequest(recordedAt: _now())));
    if (response != null) return callApi(() async => _glucoseSaved(response));
    final value = form.value!;
    return GlucoseSaved(
      valueMgDl: value,
      measuredAt: form.measuredAt.toUtc(),
      safetyNotice: SafetyNotice.forValue(value),
      queued: true,
    );
  }

  Future<MealSaved> createMeal(MealForm form) async {
    final response = await _submit(OutboxKind.meal, Map<String, dynamic>.of(form.toRequest(recordedAt: _now())));
    if (response == null) return const MealSaved(queued: true);
    return callApi(() async => _mealSaved(response));
  }

  Future<ExerciseSaved> createExercise(ExerciseForm form) async {
    final response = await _submit(OutboxKind.exercise, Map<String, dynamic>.of(form.toRequest(recordedAt: _now())));
    return ExerciseSaved(queued: response == null);
  }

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
final recordsApiProvider = Provider<RecordsApi>(
  (ref) => RecordsApi(ref.watch(dioProvider), ref.watch(clockProvider), ref.watch(outboxSenderProvider)),
);
