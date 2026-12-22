import 'package:flutter_test/flutter_test.dart';
import 'package:glucomate/core/api/api_exception.dart';
import 'package:glucomate/features/medication/medication.dart';
import 'package:glucomate/features/mission/mission.dart';
import 'package:glucomate/features/records/timeline.dart';
import 'package:glucomate/features/write/meal_write_screen.dart';
import 'package:glucomate/features/write/record_forms.dart';
import 'package:glucomate/features/write/records_api.dart';
import 'package:material_ui/material_ui.dart';
import 'package:mocktail/mocktail.dart';

import '../../support/chips.dart';
import '../../support/screen_harness.dart';
import '../medication/medication_fixture.dart';
import '../mission/mission_fixture.dart';

void main() {
  late MockRecordsApi api;

  setUpAll(() {
    registerFallbackValue(MealForm(clientRequestId: 'x', mealType: MealType.lunch, eatenAt: DateTime(2000)));
    registerFallbackValue(DateTime(2000));
  });

  setUp(() {
    api = MockRecordsApi();
    when(() => api.createMeal(any()))
        .thenAnswer((_) async => MealSaved(postMealAlarmAt: DateTime.utc(2026, 12, 16, 8)));
    when(() => api.favoriteMenus()).thenAnswer((_) async => []);
  });

  testWidgets('끼니는 지금 시간대로 골라져 있다 (15시 → 점심)', (tester) async {
    await pumpScreen(tester, const MealWriteScreen(), recordsApi: api);

    expect(chipSelected(tester, '점심'), isTrue);
    expect(find.text('오늘 15:00'), findsOneWidget);
  });

  testWidgets('끼니 · 메뉴 · 탄수 정도를 골라 저장하면 닫고 식후 알림 시각을 알려 준다', (tester) async {
    await pumpScreen(tester, const MealWriteScreen(), recordsApi: api, pushed: true);

    await tester.tap(find.text('저녁'));
    await tester.enterText(find.byKey(const Key('meal-menu')), '김치찌개, 흰쌀밥');
    await tester.tap(find.text('많이'));
    await tester.pump();
    await tester.tap(find.byKey(const Key('save')));
    await tester.pumpAndSettle();

    final form = verify(() => api.createMeal(captureAny())).captured.single as MealForm;
    expect(form.mealType, MealType.dinner);
    expect(form.menu, '김치찌개, 흰쌀밥');
    expect(form.carbs, CarbsLevel.high);
    expect(find.byKey(const Key('opener')), findsOneWidget);
    expect(find.text('17:00에 식후 혈당을 알려드릴게요'), findsOneWidget);
  });

  testWidgets('식후 알림이 없으면 저장했어요만 알려 준다', (tester) async {
    when(() => api.createMeal(any())).thenAnswer((_) async => const MealSaved());
    await pumpScreen(tester, const MealWriteScreen(), recordsApi: api, pushed: true);

    await tester.tap(find.byKey(const Key('save')));
    await tester.pumpAndSettle();

    expect(find.text('저장했어요'), findsOneWidget);
  });

  testWidgets('보내지 못한 뒤 그대로 다시 저장하면 같은 키, 고쳐서 저장하면 새 키 (PR #41 리뷰)', (tester) async {
    var calls = 0;
    when(() => api.createMeal(any())).thenAnswer((_) async {
      if (++calls <= 2) throw const NetworkException();
      return const MealSaved();
    });
    await pumpScreen(tester, const MealWriteScreen(), recordsApi: api);
    Future<void> save() async {
      await tester.tap(find.byKey(const Key('save')));
      await tester.pumpAndSettle();
    }

    await save();
    await save();
    await tester.enterText(find.byKey(const Key('meal-menu')), '비빔밥');
    await save();

    final keys = verify(() => api.createMeal(captureAny())).captured
        .cast<MealForm>()
        .map((f) => f.clientRequestId)
        .toList();
    expect(keys[0], keys[1]);
    expect(keys[2], isNot(keys[1]));
  });

  testWidgets('메뉴 없이도 저장할 수 있다', (tester) async {
    await pumpScreen(tester, const MealWriteScreen(), recordsApi: api);

    await tester.tap(find.byKey(const Key('save')));
    await tester.pumpAndSettle();

    verify(() => api.createMeal(any())).called(1);
  });

  group('자주 먹는 메뉴', () {
    testWidgets('메뉴 칸 아래 칩으로 보여 주고, 누르면 메뉴 칸에 채운다', (tester) async {
      when(() => api.favoriteMenus()).thenAnswer((_) async => ['김치찌개', '제육덮밥']);
      await pumpScreen(tester, const MealWriteScreen(), recordsApi: api);

      expect(find.text('자주 먹는 메뉴'), findsOneWidget);
      await tester.tap(find.text('제육덮밥'));
      await tester.pump();
      await tester.tap(find.byKey(const Key('save')));
      await tester.pumpAndSettle();

      final form = verify(() => api.createMeal(captureAny())).captured.single as MealForm;
      expect(form.menu, '제육덮밥');
    });

    testWidgets('메뉴 칸 글자와 같은 칩만 선택돼 보인다 (직접 입력 · 지우기 포함)', (tester) async {
      when(() => api.favoriteMenus()).thenAnswer((_) async => ['김치찌개', '제육덮밥']);
      await pumpScreen(tester, const MealWriteScreen(), recordsApi: api);

      await tester.tap(find.text('김치찌개'));
      await tester.pump();
      expect(chipSelected(tester, '김치찌개'), isTrue);

      await tester.enterText(find.byKey(const Key('meal-menu')), '김치');
      await tester.pump();
      expect(chipSelected(tester, '김치찌개'), isFalse);

      await tester.enterText(find.byKey(const Key('meal-menu')), '제육덮밥');
      await tester.pump();
      expect(chipSelected(tester, '제육덮밥'), isTrue);
    });

    testWidgets('6개까지만 보여 준다', (tester) async {
      when(() => api.favoriteMenus()).thenAnswer((_) async => [for (var i = 1; i <= 8; i++) '메뉴$i']);
      await pumpScreen(tester, const MealWriteScreen(), recordsApi: api);

      expect(find.text('메뉴6'), findsOneWidget);
      expect(find.text('메뉴7'), findsNothing);
    });

    testWidgets('없거나 불러오지 못하면 칸을 보여 주지 않고, 저장은 그대로 된다', (tester) async {
      when(() => api.favoriteMenus()).thenThrow(const NetworkException());
      await pumpScreen(tester, const MealWriteScreen(), recordsApi: api);

      expect(find.text('자주 먹는 메뉴'), findsNothing);
      await tester.tap(find.byKey(const Key('save')));
      await tester.pumpAndSettle();
      verify(() => api.createMeal(any())).called(1);
    });
  });

  testWidgets('별사탕 · 실험 · 약은 아직 보이지 않는다', (tester) async {
    await pumpScreen(tester, const MealWriteScreen(), recordsApi: api);

    for (final hidden in ['별사탕', '실험', '약']) {
      expect(find.textContaining(hidden), findsNothing, reason: hidden);
    }
  });

  testWidgets('연결이 없어 큐에 남으면 "연결되면 보낼게요"를 알리고 닫는다', (tester) async {
    when(() => api.createMeal(any())).thenAnswer((_) async => const MealSaved(queued: true));
    await pumpScreen(tester, const MealWriteScreen(), recordsApi: api, pushed: true);

    await tester.tap(find.byKey(const Key('save')));
    await tester.pumpAndSettle();

    expect(find.byKey(const Key('opener')), findsOneWidget);
    expect(find.text('연결되면 보낼게요'), findsOneWidget);
  });

  group('실험에 넣기', () {
    late MockMissionApi missions;

    setUp(() {
      missions = MockMissionApi();
      when(missions.list).thenAnswer(
        (_) async => [
          Mission.fromJson(inProgressJson()),
          Mission.fromJson(
            missionJson(id: 30, templateCode: 'M-06', status: 'IN_PROGRESS', linksMeal: false, targetMealType: null),
          ),
        ],
      );
    });

    testWidgets('진행 중인 저녁 실험이 있으면 저녁을 고를 때만 실험에 넣기가 보이고, 체크하면 실험 id를 함께 보낸다', (tester) async {
      await pumpScreen(tester, const MealWriteScreen(), recordsApi: api, missionApi: missions, pushed: true);
      expect(find.text('이번 주 실험과 연결할까요?'), findsNothing);

      await tester.tap(find.text('저녁'));
      await tester.pumpAndSettle();
      expect(find.text('이번 주 실험과 연결할까요?'), findsOneWidget);
      expect(find.text('저녁 탄수화물을 한 단계 줄이면 내 혈당은 어떨까?'), findsOneWidget);
      await tester.tap(find.text('이번 저녁을 실험에 넣기'));
      await tester.pump();
      await tester.tap(find.byKey(const Key('save')));
      await tester.pumpAndSettle();

      final form = verify(() => api.createMeal(captureAny())).captured.single as MealForm;
      expect(form.missionId, 11);
    });

    testWidgets('체크하지 않거나 끼니를 바꾸면 실험 id를 보내지 않는다', (tester) async {
      await pumpScreen(tester, const MealWriteScreen(), recordsApi: api, missionApi: missions, pushed: true);

      await tester.tap(find.text('저녁'));
      await tester.pumpAndSettle();
      await tester.tap(find.text('이번 저녁을 실험에 넣기'));
      await tester.tap(find.text('아침'));
      await tester.pumpAndSettle();
      await tester.tap(find.byKey(const Key('save')));
      await tester.pumpAndSettle();

      final form = verify(() => api.createMeal(captureAny())).captured.single as MealForm;
      expect(form.missionId, isNull);
    });
  });

  group('식사 흐름 복약', () {
    late MockMedicationApi meds;

    setUp(() {
      meds = MockMedicationApi();
      when(() => meds.day()).thenAnswer(
        (_) async => MedicationDay.fromJson({
          'date': '2026-12-16',
          'items': [logJson(scheduleId: 5, slot: 'AFTER_DINNER', slotLabel: '저녁 식후')],
        }),
      );
      when(() => meds.check(any(), any(), any(), any())).thenAnswer((_) async {});
    });

    testWidgets('저녁 식후 시점을 아직 체크 안 했으면 묻고, 먹었어요를 고르면 저장 뒤 식사 흐름으로 체크', (tester) async {
      await pumpScreen(tester, const MealWriteScreen(), recordsApi: api, medicationApi: meds, pushed: true);
      expect(find.text('저녁 식후 약도 드셨어요?'), findsNothing);

      await tester.tap(find.text('저녁'));
      await tester.pumpAndSettle();
      expect(find.text('저녁 식후 약도 드셨어요?'), findsOneWidget);
      await tester.tap(find.text('먹었어요'));
      await tester.pump();
      await tester.tap(find.byKey(const Key('save')));
      await tester.pumpAndSettle();

      verify(() => meds.check(5, DateTime(2026, 12, 16), 'TAKEN', 'MEAL_FLOW')).called(1);
    });

    testWidgets('그 끼니에 남은 시점이 둘이면(식전 · 식후) 각각 묻고 고른 것만 체크한다', (tester) async {
      when(() => meds.day()).thenAnswer(
        (_) async => MedicationDay.fromJson({
          'date': '2026-12-16',
          'items': [
            logJson(scheduleId: 4, slot: 'BEFORE_DINNER', slotLabel: '저녁 식전'),
            logJson(scheduleId: 5, slot: 'AFTER_DINNER', slotLabel: '저녁 식후'),
          ],
        }),
      );
      await pumpScreen(tester, const MealWriteScreen(), recordsApi: api, medicationApi: meds, pushed: true);

      await tester.tap(find.text('저녁'));
      await tester.pumpAndSettle();
      expect(find.text('저녁 식전 약도 드셨어요?'), findsOneWidget);
      expect(find.text('저녁 식후 약도 드셨어요?'), findsOneWidget);
      await tester.tap(find.byKey(const Key('meal-medication-5')));
      await tester.pump();
      await tester.tap(find.byKey(const Key('save')));
      await tester.pumpAndSettle();

      verify(() => meds.check(5, DateTime(2026, 12, 16), 'TAKEN', 'MEAL_FLOW')).called(1);
      verifyNever(() => meds.check(4, any(), any(), any()));
    });

    testWidgets('고르지 않으면 체크하지 않는다', (tester) async {
      await pumpScreen(tester, const MealWriteScreen(), recordsApi: api, medicationApi: meds, pushed: true);

      await tester.tap(find.text('저녁'));
      await tester.pumpAndSettle();
      await tester.tap(find.byKey(const Key('save')));
      await tester.pumpAndSettle();

      verifyNever(() => meds.check(any(), any(), any(), any()));
    });
  });
}
