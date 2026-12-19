import 'package:flutter_test/flutter_test.dart';
import 'package:glucomate/features/medication/medication.dart';
import 'package:glucomate/features/records/timeline.dart';

import 'medication_fixture.dart';

void main() {
  group('복약 문구', () {
    test('일정: 시점(직접 시각이면 시각) · 별칭 · 주기', () {
      final s = MedicationSchedule.fromJson(scheduleJson());
      expect(s.title, '아침 식후');
      expect(s.labelLine, '아침 약');
      expect(s.repeatLine, '매일');
      expect(
        MedicationSchedule.fromJson(
          scheduleJson(slot: 'CUSTOM', slotLabel: '직접 시각', customTime: '21:30:00', labels: []),
        ).title,
        '21:30',
      );
      expect(
        MedicationSchedule.fromJson(scheduleJson(repeat: 'DAYS_OF_WEEK', daysOfWeek: [1, 3, 5])).repeatLine,
        '월 · 수 · 금',
      );
      expect(MedicationSchedule.fromJson(scheduleJson(repeat: 'WEEKLY', daysOfWeek: [7])).repeatLine, '주 1회 · 일');
    });

    test('오늘 복약: 체크 상태와 시각, 체크 전 안내', () {
      DateTime toLocal(DateTime utc) => utc.add(const Duration(hours: 9));
      expect(MedicationDayItem.fromJson(logJson()).statusLine(toLocal), '먹었는지 체크해 주세요');
      expect(
        MedicationDayItem.fromJson(logJson(status: 'TAKEN', checkedAt: '2026-12-15T23:30:00Z')).statusLine(toLocal),
        '08:30에 먹었어요',
      );
      expect(
        MedicationDayItem.fromJson(logJson(status: 'MISSED', checkedAt: '2026-12-15T23:30:00Z')).statusLine(toLocal),
        '못 먹었어요',
      );
    });

    test('직접 시각인데 시각이 없으면 시점 이름으로 ("null 약" 아님)', () {
      expect(MedicationDayItem.fromJson(logJson(slot: 'CUSTOM', slotLabel: '직접 시각')).title, '직접 시각 약');
      expect(
        MedicationDayItem.fromJson(logJson(slot: 'CUSTOM', slotLabel: '직접 시각', customTime: '21:30')).title,
        '21:30 약',
      );
    });

    test('식사 흐름: 그 끼니의 식전 · 식후 시점 중 아직 체크하지 않은 것', () {
      final items = [
        MedicationDayItem.fromJson(logJson(scheduleId: 1, slot: 'AFTER_BREAKFAST')),
        MedicationDayItem.fromJson(logJson(scheduleId: 2, slot: 'BEFORE_DINNER', slotLabel: '저녁 식전')),
        MedicationDayItem.fromJson(logJson(scheduleId: 3, slot: 'AFTER_DINNER', slotLabel: '저녁 식후', status: 'TAKEN')),
        MedicationDayItem.fromJson(logJson(scheduleId: 4, slot: 'BEDTIME', slotLabel: '취침 전')),
      ];

      expect(mealFlowItems(items, MealType.dinner).map((i) => i.scheduleId), [2]);
      expect(mealFlowItems(items, MealType.breakfast).map((i) => i.scheduleId), [1]);
      expect(mealFlowItems(items, MealType.snack), isEmpty);
      expect(mealFlowQuestion(mealFlowItems(items, MealType.dinner).single), '저녁 식전 약도 드셨어요?');
    });

    test('놓친 약을 먹으라고 하거나 꾸짖는 말을 쓰지 않는다', () {
      final texts = [medicationNotice, '먹었는지 체크해 주세요', '못 먹었어요'];
      for (final word in ['지금이라도', '드세요', '용량', '복용하', '왜']) {
        expect(texts.where((t) => t.contains(word)), isEmpty, reason: word);
      }
    });
  });
}
