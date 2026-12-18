import 'package:flutter_test/flutter_test.dart';
import 'package:glucomate/core/api/api_exception.dart';
import 'package:glucomate/features/records/timeline.dart';
import 'package:glucomate/features/write/meal_write_screen.dart';
import 'package:glucomate/features/write/record_forms.dart';
import 'package:glucomate/features/write/records_api.dart';
import 'package:material_ui/material_ui.dart';
import 'package:mocktail/mocktail.dart';

import '../../support/chips.dart';
import '../../support/screen_harness.dart';

void main() {
  late MockRecordsApi api;

  setUpAll(
    () => registerFallbackValue(
      MealForm(
        clientRequestId: 'x',
        mealType: MealType.lunch,
        eatenAt: DateTime(2000),
      ),
    ),
  );

  setUp(() {
    api = MockRecordsApi();
    when(() => api.createMeal(any())).thenAnswer(
      (_) async => MealSaved(postMealAlarmAt: DateTime.utc(2026, 12, 16, 8)),
    );
  });

  testWidgets('끼니는 지금 시간대로 골라져 있다 (15시 → 점심)', (tester) async {
    await pumpScreen(tester, const MealWriteScreen(), recordsApi: api);

    expect(chipSelected(tester, '점심'), isTrue);
    expect(find.text('오늘 15:00'), findsOneWidget);
  });

  testWidgets('끼니 · 메뉴 · 탄수 정도를 골라 저장하면 닫고 식후 알림 시각을 알려 준다', (tester) async {
    await pumpScreen(
      tester,
      const MealWriteScreen(),
      recordsApi: api,
      pushed: true,
    );

    await tester.tap(find.text('저녁'));
    await tester.enterText(find.byKey(const Key('meal-menu')), '김치찌개, 흰쌀밥');
    await tester.tap(find.text('많이'));
    await tester.pump();
    await tester.tap(find.byKey(const Key('save')));
    await tester.pumpAndSettle();

    final form =
        verify(() => api.createMeal(captureAny())).captured.single as MealForm;
    expect(form.mealType, MealType.dinner);
    expect(form.menu, '김치찌개, 흰쌀밥');
    expect(form.carbs, CarbsLevel.high);
    expect(find.byKey(const Key('opener')), findsOneWidget);
    expect(find.text('17:00에 식후 혈당을 알려드릴게요'), findsOneWidget);
  });

  testWidgets('식후 알림이 없으면 저장했어요만 알려 준다', (tester) async {
    when(() => api.createMeal(any()))
        .thenAnswer((_) async => const MealSaved());
    await pumpScreen(
      tester,
      const MealWriteScreen(),
      recordsApi: api,
      pushed: true,
    );

    await tester.tap(find.byKey(const Key('save')));
    await tester.pumpAndSettle();

    expect(find.text('저장했어요'), findsOneWidget);
  });

  testWidgets('보내지 못한 뒤 그대로 다시 저장하면 같은 키, 고쳐서 저장하면 새 키 (PR #41 리뷰)', (
    tester,
  ) async {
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

  testWidgets('별사탕 · 실험 · 자주 먹는 메뉴 · 약은 아직 보이지 않는다', (tester) async {
    await pumpScreen(tester, const MealWriteScreen(), recordsApi: api);

    for (final hidden in ['별사탕', '실험', '자주 먹는', '약']) {
      expect(find.textContaining(hidden), findsNothing, reason: hidden);
    }
  });
}
