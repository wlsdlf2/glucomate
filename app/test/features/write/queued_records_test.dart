import 'package:dio/dio.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:glucomate/core/api/api_exception.dart';
import 'package:glucomate/features/outbox/outbox_sender.dart';
import 'package:glucomate/features/records/timeline.dart';
import 'package:glucomate/features/write/record_forms.dart';
import 'package:glucomate/features/write/records_api.dart';

import '../../support/memory_outbox_store.dart';

void main() {
  final now = DateTime.utc(2026, 12, 16, 6);
  late MemoryOutboxStore store;
  late Object? failure;
  late RecordsApi api;

  setUp(() {
    store = MemoryOutboxStore();
    failure = const NetworkException();
    final outbox = OutboxSender(
      store: store,
      clock: () => now,
      currentUserId: () async => 7,
      post: (kind, body) async {
        if (failure != null) throw failure!;
        return {...body, 'id': 1, 'safetyNotice': null, 'postMealAlarmAt': null, 'version': 0};
      },
    );
    api = RecordsApi(Dio(), () => now, outbox);
  });

  GlucoseForm glucose(String value) =>
      GlucoseForm(clientRequestId: 'g', context: GlucoseContext.other, valueText: value, measuredAt: now);

  test('보내지 못한 새 기록은 큐에 남고 "보내는 중"으로 돌아온다', () async {
    final saved = await api.createGlucose(glucose('120'));
    expect(saved.queued, isTrue);
    expect(saved.valueMgDl, 120);
    expect(store.items.single.clientRequestId, 'g');

    final meal = await api.createMeal(MealForm(clientRequestId: 'm', mealType: MealType.lunch, eatenAt: now));
    expect(meal.queued, isTrue);
    expect(meal.postMealAlarmAt, isNull);

    final exercise = await api.createExercise(ExerciseForm(clientRequestId: 'e', startedAt: now));
    expect(exercise.queued, isTrue);
    expect(store.items, hasLength(3));
  });

  test('보내지 못해도 낮은 · 매우 높은 수치 안내는 기기에서 바로 (70 미만 · 300 이상)', () async {
    expect((await api.createGlucose(glucose('69'))).safetyNotice, SafetyNotice.low);
    expect((await api.createGlucose(glucose('70'))).safetyNotice, isNull);
    expect((await api.createGlucose(glucose('299'))).safetyNotice, isNull);
    expect((await api.createGlucose(glucose('300'))).safetyNotice, SafetyNotice.veryHigh);
  });

  test('보내지면 서버 응답 그대로', () async {
    failure = null;
    final saved = await api.createGlucose(glucose('120'));
    expect(saved.queued, isFalse);
    expect(store.items, isEmpty);
  });
}
