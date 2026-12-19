import 'package:flutter_test/flutter_test.dart';
import 'package:glucomate/core/api/api_exception.dart';
import 'package:glucomate/features/records/timeline.dart';
import 'package:glucomate/features/reward/wallet.dart';
import 'package:glucomate/features/write/glucose_write_screen.dart';
import 'package:glucomate/features/write/record_forms.dart';
import 'package:glucomate/features/write/records_api.dart';
import 'package:material_ui/material_ui.dart';
import 'package:mocktail/mocktail.dart';

import '../../support/chips.dart';
import '../../support/screen_harness.dart';

LedgerEntry entry(int id, int amount) => LedgerEntry(id: id, amount: amount, reason: 'FASTING_RECORDED');

void main() {
  late MockRecordsApi api;

  setUpAll(() {
    registerFallbackValue(DateTime(2000));
    registerFallbackValue(GlucoseForm(clientRequestId: 'x', measuredAt: DateTime(2000)));
  });

  setUp(() {
    api = MockRecordsApi();
    when(() => api.fastingSuggested(any())).thenAnswer((_) async => false);
    when(() => api.createGlucose(any()))
        .thenAnswer((_) async => GlucoseSaved(valueMgDl: 112, measuredAt: DateTime.utc(2026, 12, 16, 6)));
  });

  Future<void> enterValue(WidgetTester tester, String value) async {
    await tester.enterText(find.byKey(const Key('glucose-value')), value);
    await tester.pump();
  }

  Future<void> save(WidgetTester tester) async {
    await tester.tap(find.byKey(const Key('save')));
    await tester.pumpAndSettle();
  }

  GlucoseForm sentForm() => verify(() => api.createGlucose(captureAny())).captured.last as GlucoseForm;

  testWidgets('공복으로 제안되면 공복이 골라져 있고 이유를 알려 준다', (tester) async {
    when(() => api.fastingSuggested(any())).thenAnswer((_) async => true);

    await pumpScreen(tester, const GlucoseWriteScreen(), recordsApi: api);

    expect(chipSelected(tester, '공복'), isTrue);
    expect(find.text("마지막 식사 후 시간이 충분히 지나 '공복'으로 골랐어요"), findsOneWidget);
  });

  testWidgets('제안이 없으면 기타가 골라져 있고 안내가 없다', (tester) async {
    await pumpScreen(tester, const GlucoseWriteScreen(), recordsApi: api);

    expect(chipSelected(tester, '기타'), isTrue);
    expect(find.textContaining('골랐어요'), findsNothing);
  });

  testWidgets('홈의 공복 타일에서 열면 제안을 묻지 않고 공복으로 시작한다', (tester) async {
    await pumpScreen(tester, const GlucoseWriteScreen(initialContext: GlucoseContext.fasting), recordsApi: api);

    expect(chipSelected(tester, '공복'), isTrue);
    verifyNever(() => api.fastingSuggested(any()));
  });

  testWidgets('수치를 적기 전에는 저장할 수 없다', (tester) async {
    await pumpScreen(tester, const GlucoseWriteScreen(), recordsApi: api);

    await save(tester);
    verifyNever(() => api.createGlucose(any()));
  });

  testWidgets('저장하면 고른 구분 · 수치 · 지금 시각으로 보내고 화면을 닫는다', (tester) async {
    await pumpScreen(tester, const GlucoseWriteScreen(), recordsApi: api, pushed: true);

    await tester.tap(find.text('식후'));
    await enterValue(tester, '138');
    await save(tester);

    final form = sentForm();
    expect(form.context, GlucoseContext.afterMeal);
    expect(form.value, 138);
    expect(form.measuredAt, testNow);
    expect(find.byKey(const Key('opener')), findsOneWidget);
    expect(find.text('저장했어요'), findsOneWidget);
  });

  testWidgets('저장 뒤 새 별사탕 지급이 보이면 안내를 별사탕 수로 바꾼다', (tester) async {
    final wallets = MockWalletApi();
    var saved = false;
    when(() => api.createGlucose(any())).thenAnswer((_) async {
      saved = true;
      return GlucoseSaved(valueMgDl: 112, measuredAt: DateTime.utc(2026, 12, 16, 6));
    });
    when(wallets.wallet).thenAnswer(
      (_) async => Wallet(
        balance: saved ? 12 : 10,
        earnedToday: saved ? 2 : 0,
        dailyCap: 15,
        recent: [if (saved) entry(10, 2), entry(9, 10)],
      ),
    );
    await pumpScreen(tester, const GlucoseWriteScreen(), recordsApi: api, walletApi: wallets, pushed: true);

    await enterValue(tester, '112');
    await save(tester);
    await tester.pump(const Duration(seconds: 3));

    expect(find.text('별사탕 +2'), findsOneWidget);
  });

  testWidgets('보내지 못해 기기에 남긴 기록은 별사탕 안내가 없다 (지갑을 다시 묻지 않음)', (tester) async {
    final wallets = MockWalletApi();
    when(wallets.wallet)
        .thenAnswer((_) async => Wallet(balance: 10, earnedToday: 0, dailyCap: 15, recent: [entry(9, 10)]));
    when(() => api.createGlucose(any()))
        .thenAnswer((_) async => GlucoseSaved(valueMgDl: 112, measuredAt: DateTime.utc(2026, 12, 16, 6), queued: true));
    await pumpScreen(tester, const GlucoseWriteScreen(), recordsApi: api, walletApi: wallets, pushed: true);

    await enterValue(tester, '112');
    await save(tester);
    await tester.pump(const Duration(seconds: 3));

    expect(find.text('연결되면 보낼게요'), findsOneWidget);
    verify(wallets.wallet).called(1);
  });

  testWidgets('수치 안내 화면으로 가는 저장도 잠시 뒤 지갑을 새로 불러온다 (다음 저장의 별사탕 안내가 섞이지 않게, PR #75 리뷰)', (tester) async {
    final wallets = MockWalletApi();
    when(wallets.wallet)
        .thenAnswer((_) async => Wallet(balance: 10, earnedToday: 0, dailyCap: 15, recent: [entry(9, 10)]));
    when(() => api.createGlucose(any())).thenAnswer(
      (_) async =>
          GlucoseSaved(valueMgDl: 62, measuredAt: DateTime.utc(2026, 12, 16, 6, 20), safetyNotice: SafetyNotice.low),
    );
    await pumpScreen(tester, const GlucoseWriteScreen(), recordsApi: api, walletApi: wallets, pushed: true);

    await enterValue(tester, '62');
    await save(tester);
    await tester.pump(const Duration(seconds: 3));

    verify(wallets.wallet).called(2);
    expect(find.textContaining('별사탕'), findsNothing);
  });

  testWidgets('낮은 수치면 낮은 수치 안내를 띄우고, 확인했어요를 누르면 닫는다', (tester) async {
    when(() => api.createGlucose(any())).thenAnswer(
      (_) async =>
          GlucoseSaved(valueMgDl: 62, measuredAt: DateTime.utc(2026, 12, 16, 6, 20), safetyNotice: SafetyNotice.low),
    );
    await pumpScreen(tester, const GlucoseWriteScreen(), recordsApi: api, pushed: true);

    await enterValue(tester, '62');
    await save(tester);

    expect(find.text('평소보다 많이 낮은 수치예요.\n지금 몸 상태를 먼저 살펴주세요.'), findsOneWidget);
    expect(find.text('62'), findsOneWidget);
    expect(find.text('방금 기록 · 15:20'), findsOneWidget);
    expect(find.text('119에 전화하기'), findsOneWidget);

    await tester.tap(find.text('확인했어요'));
    await tester.pumpAndSettle();
    expect(find.byKey(const Key('opener')), findsOneWidget);
  });

  testWidgets('매우 높은 수치면 다시 재기 · 의료진 상담 안내를 띄운다', (tester) async {
    when(() => api.createGlucose(any())).thenAnswer(
      (_) async =>
          GlucoseSaved(valueMgDl: 320, measuredAt: DateTime.utc(2026, 12, 16, 6), safetyNotice: SafetyNotice.veryHigh),
    );
    await pumpScreen(tester, const GlucoseWriteScreen(), recordsApi: api, pushed: true);

    await enterValue(tester, '320');
    await save(tester);

    expect(find.text('평소보다 많이 높은 수치예요.\n잠시 뒤 다시 재 보세요.'), findsOneWidget);
    expect(find.text('다시 재기'), findsOneWidget);
    for (final banned in ['위험', '비정상', '치료', '예측']) {
      expect(find.textContaining(banned), findsNothing, reason: banned);
    }
  });

  testWidgets('다시 재기를 누르면 새 혈당 적기 화면이 열린다', (tester) async {
    when(() => api.createGlucose(any())).thenAnswer(
      (_) async =>
          GlucoseSaved(valueMgDl: 62, measuredAt: DateTime.utc(2026, 12, 16, 6), safetyNotice: SafetyNotice.low),
    );
    await pumpScreen(tester, const GlucoseWriteScreen(), recordsApi: api, pushed: true);
    await enterValue(tester, '62');
    await save(tester);

    await tester.tap(find.text('다시 재기'));
    await tester.pumpAndSettle();

    expect(find.byType(GlucoseWriteScreen), findsOneWidget);
    expect(tester.widget<EditableText>(find.byType(EditableText).first).controller.text, isEmpty);
  });

  testWidgets('보내지 못하면 화면에 남아 알려 주고, 다시 저장해도 같은 멱등 키를 쓴다', (tester) async {
    var calls = 0;
    when(() => api.createGlucose(any())).thenAnswer((_) async {
      if (++calls == 1) throw const NetworkException();
      return GlucoseSaved(valueMgDl: 112, measuredAt: DateTime.utc(2026, 12, 16, 6));
    });
    await pumpScreen(tester, const GlucoseWriteScreen(), recordsApi: api, pushed: true);
    await enterValue(tester, '112');

    await save(tester);
    expect(find.text('인터넷 연결을 확인해 주세요.'), findsOneWidget);
    expect(find.byType(GlucoseWriteScreen), findsOneWidget);

    await save(tester);
    final forms = verify(() => api.createGlucose(captureAny())).captured.cast<GlucoseForm>();
    expect(forms, hasLength(2));
    expect(forms[0].clientRequestId, forms[1].clientRequestId);
    expect(find.byKey(const Key('opener')), findsOneWidget);
  });

  testWidgets('보내지 못한 뒤 내용을 고쳐 다시 저장하면 새 멱등 키를 쓴다 (PR #41 리뷰)', (tester) async {
    var calls = 0;
    when(() => api.createGlucose(any())).thenAnswer((_) async {
      if (++calls == 1) throw const NetworkException();
      return GlucoseSaved(valueMgDl: 118, measuredAt: DateTime.utc(2026, 12, 16, 6));
    });
    await pumpScreen(tester, const GlucoseWriteScreen(), recordsApi: api);
    await enterValue(tester, '112');
    await save(tester);

    await enterValue(tester, '118');
    await save(tester);

    final forms = verify(() => api.createGlucose(captureAny())).captured.cast<GlucoseForm>();
    expect(forms.map((form) => form.value), [112, 118]);
    expect(forms[0].clientRequestId, isNot(forms[1].clientRequestId));
  });

  testWidgets('다시 재기는 직전 측정 구분을 이어받는다 (PR #41 리뷰)', (tester) async {
    when(() => api.createGlucose(any())).thenAnswer(
      (_) async =>
          GlucoseSaved(valueMgDl: 62, measuredAt: DateTime.utc(2026, 12, 16, 6), safetyNotice: SafetyNotice.low),
    );
    await pumpScreen(tester, const GlucoseWriteScreen(initialContext: GlucoseContext.fasting), recordsApi: api);
    await enterValue(tester, '62');
    await save(tester);

    await tester.tap(find.text('다시 재기'));
    await tester.pumpAndSettle();

    expect(chipSelected(tester, '공복'), isTrue);
  });

  testWidgets('서버가 수치 범위를 거절하면 그 안내를 보여 준다', (tester) async {
    when(() => api.createGlucose(any())).thenThrow(
      const ServerException(
        statusCode: 400,
        code: 'VALIDATION_FAILED',
        message: '입력값을 확인해 주세요.',
        fieldErrors: [
          FieldError(field: 'valueMgDl', code: 'GLUCOSE_VALUE_OUT_OF_RANGE', message: '혈당 수치는 20~600 사이여야 합니다.'),
        ],
      ),
    );
    await pumpScreen(tester, const GlucoseWriteScreen(), recordsApi: api);

    await enterValue(tester, '900');
    await save(tester);

    expect(find.text('혈당 수치는 20~600 사이여야 합니다.'), findsOneWidget);
  });

  testWidgets('별사탕 안내는 아직 보이지 않는다', (tester) async {
    await pumpScreen(tester, const GlucoseWriteScreen(), recordsApi: api);

    expect(find.textContaining('별사탕'), findsNothing);
  });

  testWidgets('연결이 없어 큐에 남으면 "연결되면 보낼게요"를 알리고 닫는다', (tester) async {
    when(() => api.createGlucose(any()))
        .thenAnswer((_) async => GlucoseSaved(valueMgDl: 112, measuredAt: DateTime.utc(2026, 12, 16, 6), queued: true));
    await pumpScreen(tester, const GlucoseWriteScreen(), recordsApi: api, pushed: true);

    await enterValue(tester, '112');
    await tester.tap(find.byKey(const Key('save')));
    await tester.pumpAndSettle();

    expect(find.byKey(const Key('opener')), findsOneWidget);
    expect(find.text('연결되면 보낼게요'), findsOneWidget);
  });

  testWidgets('큐에 남아도 낮은 수치 안내는 바로 보여 준다', (tester) async {
    when(() => api.createGlucose(any())).thenAnswer(
      (_) async => GlucoseSaved(
        valueMgDl: 60,
        measuredAt: DateTime.utc(2026, 12, 16, 6),
        safetyNotice: SafetyNotice.low,
        queued: true,
      ),
    );
    await pumpScreen(tester, const GlucoseWriteScreen(), recordsApi: api);

    await enterValue(tester, '60');
    await tester.tap(find.byKey(const Key('save')));
    await tester.pumpAndSettle();

    expect(find.textContaining('평소보다 많이 낮은 수치예요'), findsOneWidget);
  });
}
