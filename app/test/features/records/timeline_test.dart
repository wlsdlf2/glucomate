import 'package:flutter_test/flutter_test.dart';
import 'package:glucomate/features/records/timeline.dart';

import 'timeline_fixture.dart';

void main() {
  group('타임라인 응답 읽기', () {
    test('날짜 · 공복 값 · 항목 종류를 읽는다', () {
      final day = TimelineDay.fromJson(
        dayJson(
          fasting: fastingJson(),
          items: [mealJson(), exerciseJson(), glucoseJson()],
        ),
      );

      expect(day.date, DateTime(2026, 12, 16));
      expect(day.fasting!.valueMgDl, 112);
      expect(day.fasting!.measuredAt, DateTime.utc(2026, 12, 15, 22, 42));
      expect(day.items.map((item) => item.runtimeType), [
        MealItem,
        ExerciseItem,
        GlucoseItem,
      ]);
    });

    test('식사의 끼니 · 탄수 · 출처 · 짝 · 식후 알림 시각을 읽는다', () {
      final day = TimelineDay.fromJson(
        dayJson(
          items: [
            mealJson(
              mealType: 'DINNER',
              carbsLevel: 'HIGH',
              source: 'NOTIFICATION',
              pair: pairJson(after: pointJson(31, 138, '2026-12-16T11:00:00Z')),
              postMealAlarmAt: '2026-12-16T11:05:00Z',
            ),
          ],
        ),
      );

      final meal = day.items.single as MealItem;
      expect(meal.mealType, MealType.dinner);
      expect(meal.carbsLevel, CarbsLevel.high);
      expect(meal.fromNotification, isTrue);
      expect(meal.pair!.before, isNull);
      expect(meal.pair!.after!.valueMgDl, 138);
      expect(meal.postMealAlarmAt, DateTime.utc(2026, 12, 16, 11, 5));
    });

    test('공복 값이 없고, 식후 알림 시각 · 식후 운동 값이 없는 응답도 읽는다', () {
      final meal = mealJson()..remove('postMealAlarmAt');
      final exercise = exerciseJson()..remove('afterMeal');

      final day = TimelineDay.fromJson(dayJson(items: [meal, exercise]));

      expect(day.fasting, isNull);
      expect((day.items[0] as MealItem).postMealAlarmAt, isNull);
      expect((day.items[1] as ExerciseItem).afterMeal, isFalse);
    });

    test('끼니 · 운동 강도처럼 꼭 있어야 하는 값을 모르면 그 항목만 건너뛰고, 모르는 탄수 정도는 없는 것으로 본다 (PR #39 리뷰)', () {
      final day = TimelineDay.fromJson(
        dayJson(
          items: [
            mealJson(id: 1, mealType: 'BRUNCH'),
            exerciseJson(id: 2, intensity: 'EXTREME'),
            mealJson(id: 3, carbsLevel: 'VERY_HIGH'),
            glucoseJson(id: 4),
          ],
        ),
      );

      expect(day.items.map((item) => item.id), [3, 4]);
      expect((day.items.first as MealItem).carbsLevel, isNull);
    });

    test('모르는 항목 종류는 건너뛴다 (서버가 먼저 새 종류를 보내도 앱이 멈추지 않게)', () {
      final day = TimelineDay.fromJson(
        dayJson(
          items: [
            {'type': 'MEDICATION', 'id': 1},
            glucoseJson(),
          ],
        ),
      );

      expect(day.items.single, isA<GlucoseItem>());
    });
  });
}
