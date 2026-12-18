import 'package:flutter_test/flutter_test.dart';
import 'package:glucomate/features/records/timeline.dart';
import 'package:glucomate/features/write/exercise_write_screen.dart';
import 'package:glucomate/features/write/record_forms.dart';
import 'package:glucomate/features/write/records_api.dart';
import 'package:material_ui/material_ui.dart';
import 'package:mocktail/mocktail.dart';

import '../../support/chips.dart';
import '../../support/screen_harness.dart';

void main() {
  late MockRecordsApi api;

  setUpAll(() => registerFallbackValue(ExerciseForm(clientRequestId: 'x', startedAt: DateTime(2000))));

  setUp(() {
    api = MockRecordsApi();
    when(() => api.createExercise(any())).thenAnswer((_) async => const ExerciseSaved());
  });

  Future<ExerciseForm> saveAndCapture(WidgetTester tester) async {
    await tester.tap(find.byKey(const Key('save')));
    await tester.pumpAndSettle();
    return verify(() => api.createExercise(captureAny())).captured.single as ExerciseForm;
  }

  testWidgets('기본은 걷기 · 15분 · 가벼움 · 지금', (tester) async {
    await pumpScreen(tester, const ExerciseWriteScreen(), recordsApi: api);

    expect(chipSelected(tester, '걷기'), isTrue);
    expect(chipSelected(tester, '15분'), isTrue);
    expect(find.text('가벼움'), findsOneWidget);
    expect(find.text('오늘 15:00'), findsOneWidget);
  });

  testWidgets('종류 · 시간 칩을 고르면 저장 요청에 담기고 화면을 닫는다', (tester) async {
    await pumpScreen(tester, const ExerciseWriteScreen(), recordsApi: api, pushed: true);

    await tester.tap(find.text('근력'));
    await tester.tap(find.text('30분'));
    await tester.pump();
    expect(find.byKey(const Key('duration-value')), findsOneWidget);
    expect(find.text('30'), findsOneWidget);

    final form = await saveAndCapture(tester);
    expect(form.kind, ExerciseKind.strength);
    expect(form.durationMin, 30);
    expect(find.byKey(const Key('opener')), findsOneWidget);
  });

  testWidgets('직접을 누르면 분을 적을 수 있다', (tester) async {
    await pumpScreen(tester, const ExerciseWriteScreen(), recordsApi: api);

    await tester.tap(find.text('직접'));
    await tester.pumpAndSettle();
    await tester.enterText(find.byKey(const Key('duration-input')), '45');
    await tester.tap(find.text('확인'));
    await tester.pumpAndSettle();

    expect(chipSelected(tester, '직접'), isTrue);
    expect((await saveAndCapture(tester)).durationMin, 45);
  });

  testWidgets('강도를 누르면 고를 수 있다', (tester) async {
    await pumpScreen(tester, const ExerciseWriteScreen(), recordsApi: api);

    await tester.tap(find.byKey(const Key('intensity-row')));
    await tester.pumpAndSettle();
    await tester.tap(find.text('힘듦').last);
    await tester.pumpAndSettle();

    expect((await saveAndCapture(tester)).intensity, ExerciseIntensity.hard);
  });

  testWidgets('별사탕 안내와 저장 전 식후 운동 안내는 보이지 않는다', (tester) async {
    await pumpScreen(tester, const ExerciseWriteScreen(), recordsApi: api);

    expect(find.textContaining('별사탕'), findsNothing);
    expect(find.textContaining('식후 운동'), findsNothing);
  });

  testWidgets('연결이 없어 큐에 남으면 "연결되면 보낼게요"를 알리고 닫는다', (tester) async {
    when(() => api.createExercise(any())).thenAnswer((_) async => const ExerciseSaved(queued: true));
    await pumpScreen(tester, const ExerciseWriteScreen(), recordsApi: api, pushed: true);

    await tester.tap(find.byKey(const Key('save')));
    await tester.pumpAndSettle();

    expect(find.byKey(const Key('opener')), findsOneWidget);
    expect(find.text('연결되면 보낼게요'), findsOneWidget);
  });
}
