import 'package:flutter_test/flutter_test.dart';
import 'package:glucomate/features/medication/medication.dart';
import 'package:glucomate/features/medication/medication_schedule_screen.dart';
import 'package:material_ui/material_ui.dart';
import 'package:mocktail/mocktail.dart';

import '../../support/screen_harness.dart';
import 'medication_fixture.dart';

void main() {
  late MockMedicationApi api;

  setUpAll(() => registerFallbackValue(const MedicationScheduleInput(slot: MedicationSlot.wakeUp)));

  setUp(() => api = MockMedicationApi());

  group('복약 일정', () {
    testWidgets('일정 목록(시점 · 별칭 · 주기)과 안내 문구', (tester) async {
      when(api.schedules).thenAnswer((_) async => [MedicationSchedule.fromJson(scheduleJson())]);

      await pumpScreen(tester, const MedicationScheduleScreen(), medicationApi: api);

      expect(find.text('아침 식후'), findsOneWidget);
      expect(find.text('아침 약 · 매일'), findsOneWidget);
      expect(find.text(medicationNotice), findsOneWidget);
    });

    testWidgets('일정이 없으면 안내', (tester) async {
      when(api.schedules).thenAnswer((_) async => []);

      await pumpScreen(tester, const MedicationScheduleScreen(), medicationApi: api);

      expect(find.text('드시는 약이 있으면 시점을 추가해 주세요'), findsOneWidget);
    });

    testWidgets('시점 추가: 이미 있는 시점은 고를 수 없고, 시점 · 별칭 · 요일을 골라 저장', (tester) async {
      when(api.schedules).thenAnswer((_) async => [MedicationSchedule.fromJson(scheduleJson())]);
      when(
        () => api.create(any()),
      ).thenAnswer((_) async => MedicationSchedule.fromJson(scheduleJson(id: 2, slot: 'BEDTIME', slotLabel: '취침 전')));
      await pumpScreen(tester, const MedicationScheduleScreen(), medicationApi: api);

      await tester.tap(find.text('시점 추가'));
      await tester.pumpAndSettle();
      expect(find.descendant(of: find.byKey(const Key('slot-chips')), matching: find.text('아침 식후')), findsNothing);
      await tester.tap(find.text('취침 전'));
      await tester.enterText(find.byKey(const Key('medication-label')), ' 저녁 약 ');
      await tester.tap(find.text('요일'));
      await tester.pumpAndSettle();
      await tester.tap(find.text('월'));
      await tester.tap(find.text('목'));
      await tester.pump();
      await tester.tap(find.text('저장'));
      await tester.pumpAndSettle();

      final input = verify(() => api.create(captureAny())).captured.single as MedicationScheduleInput;
      expect(input.slot, MedicationSlot.bedtime);
      expect(input.labels, ['저녁 약']);
      expect(input.repeat, 'DAYS_OF_WEEK');
      expect(input.daysOfWeek, [1, 4]);
    });

    testWidgets('지우기는 한 번 더 묻는다', (tester) async {
      when(api.schedules).thenAnswer((_) async => [MedicationSchedule.fromJson(scheduleJson())]);
      when(() => api.delete(1)).thenAnswer((_) async {});
      await pumpScreen(tester, const MedicationScheduleScreen(), medicationApi: api);

      await tester.tap(find.byTooltip('지우기'));
      await tester.pumpAndSettle();
      await tester.tap(find.text('지우기').last);
      await tester.pumpAndSettle();

      verify(() => api.delete(1)).called(1);
    });
  });
}
