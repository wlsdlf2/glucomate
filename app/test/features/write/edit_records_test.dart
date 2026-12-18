import 'package:flutter_test/flutter_test.dart';
import 'package:glucomate/core/api/api_exception.dart';
import 'package:glucomate/features/records/timeline.dart';
import 'package:glucomate/features/records/timeline_rows.dart';
import 'package:glucomate/features/write/exercise_write_screen.dart';
import 'package:glucomate/features/write/glucose_write_screen.dart';
import 'package:glucomate/features/write/meal_write_screen.dart';
import 'package:glucomate/features/write/record_forms.dart';
import 'package:glucomate/features/write/records_api.dart';
import 'package:material_ui/material_ui.dart';
import 'package:mocktail/mocktail.dart';

import '../../support/chips.dart';
import '../../support/screen_harness.dart';

final _glucoseRef = GlucoseRef(id: 7, measuredAt: DateTime.utc(2026, 12, 16, 5, 30));

GlucoseRecord _record({String? memo = '운동 후'}) => GlucoseRecord(
  id: 7,
  valueMgDl: 112,
  measuredAt: DateTime.utc(2026, 12, 16, 5, 30),
  context: GlucoseContext.afterMeal,
  memo: memo,
  version: 3,
);

final _meal = MealItem(
  id: 10,
  version: 2,
  mealType: MealType.dinner,
  eatenAt: DateTime.utc(2026, 12, 16, 9),
  menuText: '김치찌개',
  carbsLevel: CarbsLevel.high,
);

final _exercise = ExerciseItem(
  id: 20,
  version: 1,
  kind: ExerciseKind.run,
  startedAt: DateTime.utc(2026, 12, 16, 10),
  durationMin: 25,
  intensity: ExerciseIntensity.moderate,
);

void main() {
  late MockRecordsApi api;

  setUpAll(() {
    registerFallbackValue(DateTime(2000));
    registerFallbackValue(GlucoseForm(clientRequestId: 'x', measuredAt: DateTime(2000)));
    registerFallbackValue(MealForm(clientRequestId: 'x', mealType: MealType.lunch, eatenAt: DateTime(2000)));
    registerFallbackValue(ExerciseForm(clientRequestId: 'x', startedAt: DateTime(2000)));
    registerFallbackValue(RecordKind.glucose);
  });

  setUp(() {
    api = MockRecordsApi();
    when(() => api.findGlucose(7, any())).thenAnswer((_) async => _record());
    when(() => api.updateGlucose(any()))
        .thenAnswer((_) async => GlucoseSaved(valueMgDl: 118, measuredAt: DateTime.utc(2026, 12, 16, 5, 30)));
    when(() => api.updateMeal(any())).thenAnswer((_) async => const MealSaved());
    when(() => api.updateExercise(any())).thenAnswer((_) async {});
    when(() => api.deleteRecord(any(), any())).thenAnswer((_) async {});
  });

  Future<void> save(WidgetTester tester) async {
    await tester.tap(find.byKey(const Key('save')));
    await tester.pumpAndSettle();
  }

  Future<void> deleteAndConfirm(WidgetTester tester) async {
    await tester.tap(find.byKey(const Key('delete')));
    await tester.pumpAndSettle();
    expect(find.text('이 기록을 지울까요?'), findsOneWidget);
    await tester.tap(find.text('지우기'));
    await tester.pumpAndSettle();
  }

  group('혈당 고치기', () {
    testWidgets('원래 기록을 불러와 채운다 (서울 시각으로 보인다)', (tester) async {
      await pumpScreen(tester, GlucoseWriteScreen(edit: _glucoseRef), recordsApi: api);

      expect(find.text('혈당 고치기'), findsOneWidget);
      expect(find.text('112'), findsOneWidget);
      expect(chipSelected(tester, '식후'), isTrue);
      expect(find.text('오늘 14:30'), findsOneWidget);
      expect(find.text('운동 후'), findsOneWidget);
      verifyNever(() => api.fastingSuggested(any()));
    });

    testWidgets('고쳐서 저장하면 그 기록 · version으로 보내고 닫는다', (tester) async {
      await pumpScreen(tester, GlucoseWriteScreen(edit: _glucoseRef), recordsApi: api, pushed: true);

      await tester.enterText(find.byKey(const Key('glucose-value')), '118');
      await tester.pump();
      await save(tester);

      final form = verify(() => api.updateGlucose(captureAny())).captured.single as GlucoseForm;
      expect(form.recordId, 7);
      expect(form.version, 3);
      expect(form.value, 118);
      expect(find.byKey(const Key('opener')), findsOneWidget);
      expect(find.text('고쳤어요'), findsOneWidget);
    });

    testWidgets('지우기를 확인하면 지우고 닫는다, 취소하면 그대로', (tester) async {
      await pumpScreen(tester, GlucoseWriteScreen(edit: _glucoseRef), recordsApi: api, pushed: true);

      await tester.tap(find.byKey(const Key('delete')));
      await tester.pumpAndSettle();
      await tester.tap(find.text('취소'));
      await tester.pumpAndSettle();
      verifyNever(() => api.deleteRecord(any(), any()));

      await deleteAndConfirm(tester);
      verify(() => api.deleteRecord(RecordKind.glucose, 7)).called(1);
      expect(find.byKey(const Key('opener')), findsOneWidget);
      expect(find.text('지웠어요'), findsOneWidget);
    });

    testWidgets('다른 기기에서 먼저 고쳤으면 서버 안내를 보여 준다', (tester) async {
      when(() => api.updateGlucose(any())).thenThrow(
        const ServerException(
          statusCode: 409,
          code: 'RECORD_VERSION_CONFLICT',
          message: '다른 기기에서 먼저 수정했어요. 최신 기록을 다시 불러와 주세요.',
        ),
      );
      await pumpScreen(tester, GlucoseWriteScreen(edit: _glucoseRef), recordsApi: api);

      await save(tester);

      expect(find.text('다른 기기에서 먼저 수정했어요. 최신 기록을 다시 불러와 주세요.'), findsOneWidget);
    });

    testWidgets('불러오지 못하면 안내와 다시 시도 (PR #43 리뷰)', (tester) async {
      var calls = 0;
      when(() => api.findGlucose(7, any())).thenAnswer((_) async {
        if (++calls == 1) {
          throw const ServerException(statusCode: 200, code: 'UNEXPECTED_RESPONSE', message: '일시적인 문제가 생겼어요.');
        }
        return _record();
      });
      await pumpScreen(tester, GlucoseWriteScreen(edit: _glucoseRef), recordsApi: api);
      expect(find.text('일시적인 문제가 생겼어요.'), findsOneWidget);

      await tester.tap(find.text('다시 시도'));
      await tester.pumpAndSettle();

      expect(find.text('112'), findsOneWidget);
    });

    testWidgets('시각을 그대로 두면 원래 시각으로 보낸다 (기기 시각 변환, PR #43 리뷰)', (tester) async {
      await pumpScreen(
        tester,
        GlucoseWriteScreen(edit: _glucoseRef),
        recordsApi: api,
        toLocal: (utc) => utc.toLocal(),
      );

      await save(tester);

      final form = verify(() => api.updateGlucose(captureAny())).captured.single as GlucoseForm;
      expect(form.toUpdateRequest()['measuredAt'], '2026-12-16T05:30:00.000Z');
    });

    testWidgets('기록을 찾지 못하면 알려 준다 (이미 지워짐)', (tester) async {
      when(() => api.findGlucose(7, any())).thenAnswer((_) async => null);

      await pumpScreen(tester, GlucoseWriteScreen(edit: _glucoseRef), recordsApi: api);

      expect(find.text('기록을 찾지 못했어요. 이미 지워졌을 수 있어요.'), findsOneWidget);
      expect(find.byKey(const Key('save')), findsNothing);
    });
  });

  group('식사 고치기', () {
    testWidgets('타임라인 값으로 채우고, 고쳐서 저장하면 version과 함께 보낸다', (tester) async {
      await pumpScreen(tester, MealWriteScreen(edit: _meal), recordsApi: api, pushed: true);

      expect(find.text('식사 고치기'), findsOneWidget);
      expect(chipSelected(tester, '저녁'), isTrue);
      expect(chipSelected(tester, '많이'), isTrue);
      expect(find.text('김치찌개'), findsOneWidget);
      expect(find.text('오늘 18:00'), findsOneWidget);

      await tester.tap(find.text('보통'));
      await tester.pump();
      await save(tester);

      final form = verify(() => api.updateMeal(captureAny())).captured.single as MealForm;
      expect(form.recordId, 10);
      expect(form.version, 2);
      expect(form.carbs, CarbsLevel.medium);
      expect(find.text('고쳤어요'), findsOneWidget);
    });

    testWidgets('그램으로 적은 탄수는 안내해 준다', (tester) async {
      final meal = MealItem(
        id: 11,
        version: 0,
        mealType: MealType.snack,
        eatenAt: DateTime.utc(2026, 12, 16, 5),
        carbsG: 60,
      );

      await pumpScreen(tester, MealWriteScreen(edit: meal), recordsApi: api);

      expect(find.text('탄수 60g로 적었어요. 정도를 고르면 바뀌어요.'), findsOneWidget);
    });

    testWidgets('지우기를 확인하면 식사를 지운다', (tester) async {
      await pumpScreen(tester, MealWriteScreen(edit: _meal), recordsApi: api, pushed: true);

      await deleteAndConfirm(tester);

      verify(() => api.deleteRecord(RecordKind.meal, 10)).called(1);
    });
  });

  group('운동 고치기', () {
    testWidgets('타임라인 값으로 채우고, 고쳐서 저장하면 version과 함께 보낸다', (tester) async {
      await pumpScreen(tester, ExerciseWriteScreen(edit: _exercise), recordsApi: api, pushed: true);

      expect(find.text('운동 고치기'), findsOneWidget);
      expect(chipSelected(tester, '달리기'), isTrue);
      expect(chipSelected(tester, '직접'), isTrue);
      expect(find.text('25'), findsOneWidget);
      expect(find.text('보통'), findsOneWidget);

      await tester.tap(find.text('30분'));
      await tester.pump();
      await save(tester);

      final form = verify(() => api.updateExercise(captureAny())).captured.single as ExerciseForm;
      expect(form.recordId, 20);
      expect(form.version, 1);
      expect(form.durationMin, 30);
    });

    testWidgets('지우기를 확인하면 운동을 지운다', (tester) async {
      await pumpScreen(tester, ExerciseWriteScreen(edit: _exercise), recordsApi: api, pushed: true);

      await deleteAndConfirm(tester);

      verify(() => api.deleteRecord(RecordKind.exercise, 20)).called(1);
    });
  });

  testWidgets('새로 적을 때는 지우기 버튼이 없다', (tester) async {
    when(() => api.fastingSuggested(any())).thenAnswer((_) async => false);
    await pumpScreen(tester, const GlucoseWriteScreen(), recordsApi: api);

    expect(find.byKey(const Key('delete')), findsNothing);
  });
}
