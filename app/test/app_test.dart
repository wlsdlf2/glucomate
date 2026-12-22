import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:glucomate/app.dart';
import 'package:glucomate/core/connectivity.dart';
import 'package:glucomate/features/auth/auth_api.dart';
import 'package:glucomate/features/auth/auth_providers.dart';
import 'package:glucomate/features/auth/token_store.dart';
import 'package:glucomate/features/comeback/comeback.dart';
import 'package:glucomate/features/comeback/comeback_api.dart';
import 'package:glucomate/features/consent/consent_form.dart';
import 'package:glucomate/features/records/timeline.dart';
import 'package:glucomate/features/records/timeline_api.dart';
import 'package:glucomate/features/user/user_api.dart';
import 'package:glucomate/features/user/user_profile.dart';
import 'package:glucomate/features/write/record_forms.dart';
import 'package:glucomate/features/write/records_api.dart';
import 'package:glucomate/features/outbox/outbox_providers.dart';
import 'package:material_ui/material_ui.dart';
import 'package:mocktail/mocktail.dart';

import 'features/consent/consent_fixture.dart';
import 'support/memory_token_store.dart';
import 'support/screen_harness.dart' show MockComebackApi, memoryOutbox;

class _MockAuthApi extends Mock implements AuthApi {}

class _MockUserApi extends Mock implements UserApi {}

class _MockTimelineApi extends Mock implements TimelineApi {}

class _MockRecordsApi extends Mock implements RecordsApi {}

const _tokens = Tokens(accessToken: 'a', refreshToken: 'r');

void main() {
  late MemoryTokenStore store;
  late _MockAuthApi authApi;
  late _MockUserApi userApi;
  late _MockTimelineApi timelineApi;
  late _MockRecordsApi recordsApi;
  late MockComebackApi comebackApi;

  setUpAll(() {
    registerFallbackValue(const ConsentForm());
    registerFallbackValue(DateTime(2000));
    registerFallbackValue(GlucoseForm(clientRequestId: 'x', measuredAt: DateTime(2000)));
    registerFallbackValue(MealForm(clientRequestId: 'x', mealType: MealType.lunch, eatenAt: DateTime(2000)));
  });

  setUp(() {
    store = MemoryTokenStore();
    authApi = _MockAuthApi();
    userApi = _MockUserApi();
    timelineApi = _MockTimelineApi();
    recordsApi = _MockRecordsApi();
    comebackApi = MockComebackApi();
    when(comebackApi.get).thenAnswer((_) async => const Comeback(due: false, lastRecordedOn: null));
    when(comebackApi.checked).thenAnswer((_) async {});
    when(() => recordsApi.fastingSuggested(any())).thenAnswer((_) async => false);
    when(() => timelineApi.day(any())).thenAnswer(
      (_) async => TimelineDay.fromJson({'date': '2026-12-16', 'timezone': 'Asia/Seoul', 'fasting': null, 'items': []}),
    );
    when(() => userApi.timezone()).thenAnswer((_) async => 'Asia/Seoul');
    when(() => userApi.theme()).thenAnswer((_) async => 'SKY');
    when(() => authApi.logout(any())).thenAnswer((_) async {});
  });

  Future<void> pumpApp(WidgetTester tester) async {
    await tester.pumpWidget(
      ProviderScope(
        overrides: [
          tokenStoreProvider.overrideWithValue(store),
          authApiProvider.overrideWithValue(authApi),
          userApiProvider.overrideWithValue(userApi),
          timelineApiProvider.overrideWithValue(timelineApi),
          comebackApiProvider.overrideWithValue(comebackApi),
          recordsApiProvider.overrideWithValue(recordsApi),
          // 기기 DB · 네트워크 상태 플러그인 대신
          outboxSenderProvider.overrideWithValue(memoryOutbox()),
          connectivityChangesProvider.overrideWithValue(const Stream.empty()),
          devLoginProvider.overrideWithValue(true),
        ],
        child: const GlucomateApp(),
      ),
    );
    await tester.pumpAndSettle();
  }

  group('로그인 · 동의를 마친 상태에서', () {
    setUp(() {
      store.tokens = _tokens;
      when(() => userApi.requiredConsentsCompleted()).thenAnswer((_) async => true);
      when(() => userApi.onboardingCompleted()).thenAnswer((_) async => true);
    });

    testWidgets('오래 쉬고 돌아오면 홈 위에 복귀 환영이 한 번 열리고, 시작하면 홈으로', (tester) async {
      when(comebackApi.get).thenAnswer((_) async => Comeback(due: true, lastRecordedOn: DateTime(2026, 11, 18)));
      await pumpApp(tester);
      expect(find.byKey(const Key('screen-comeback')), findsOneWidget);

      await tester.tap(find.byKey(const Key('comeback-start')));
      await tester.pumpAndSettle();

      expect(find.byKey(const Key('screen-comeback')), findsNothing);
      expect(find.byKey(const Key('screen-today')), findsOneWidget);
    });

    testWidgets('하단 메뉴는 오늘 · 기록 · 인사이트 · 마이이고 처음에는 오늘이 열린다', (tester) async {
      await pumpApp(tester);

      final nav = find.byKey(const Key('bottom-nav'));
      for (final label in ['오늘', '기록', '인사이트', '마이']) {
        expect(find.descendant(of: nav, matching: find.text(label)), findsOneWidget);
      }
      expect(find.byKey(const Key('screen-today')), findsOneWidget);
    });

    testWidgets('하단 메뉴를 누르면 그 화면으로 바뀐다', (tester) async {
      await pumpApp(tester);
      final nav = find.byKey(const Key('bottom-nav'));

      await tester.tap(find.descendant(of: nav, matching: find.text('기록')));
      await tester.pumpAndSettle();
      expect(find.byKey(const Key('screen-records')), findsOneWidget);

      await tester.tap(find.descendant(of: nav, matching: find.text('마이')));
      await tester.pumpAndSettle();
      expect(find.byKey(const Key('screen-my')), findsOneWidget);
    });

    testWidgets('낮은 수치 안내에서 확인하면 오늘로 돌아오고, 다른 기록을 적고 닫아도 혈당 적기가 다시 나오지 않는다', (tester) async {
      when(() => recordsApi.createGlucose(any())).thenAnswer(
        (_) async =>
            GlucoseSaved(valueMgDl: 62, measuredAt: DateTime.utc(2026, 12, 16), safetyNotice: SafetyNotice.low),
      );
      when(() => recordsApi.createMeal(any())).thenAnswer((_) async => const MealSaved());
      // 휴대폰 화면 크기 (기본 800x600에서는 작성 화면 아래 버튼이 가려진다)
      tester.view
        ..physicalSize = const Size(1080, 2400)
        ..devicePixelRatio = 2.625;
      addTearDown(tester.view.reset);
      await pumpApp(tester);

      await tester.tap(find.text('혈당 적기'));
      await tester.pumpAndSettle();
      await tester.enterText(find.byKey(const Key('glucose-value')), '62');
      await tester.pump();
      await tester.tap(find.byKey(const Key('save')));
      await tester.pumpAndSettle();
      await tester.tap(find.text('확인했어요'));
      await tester.pumpAndSettle();
      expect(find.byKey(const Key('screen-today')), findsOneWidget);

      await tester.tap(find.text('식사 적기'));
      await tester.pumpAndSettle();
      await tester.tap(find.byKey(const Key('save')));
      await tester.pumpAndSettle();

      expect(find.byKey(const Key('screen-today')), findsOneWidget);
      expect(find.text('혈당 적기'), findsOneWidget); // 홈의 버튼만 (작성 화면 제목이 아님)
      expect(find.byKey(const Key('glucose-value')), findsNothing);
    });

    testWidgets('기록 탭에서 식사 행을 누르면 식사 고치기가 열린다', (tester) async {
      when(() => timelineApi.day(any())).thenAnswer(
        (_) async => TimelineDay.fromJson({
          'date': '2026-12-16',
          'timezone': 'Asia/Seoul',
          'fasting': null,
          'items': [
            {
              'type': 'MEAL',
              'id': 10,
              'mealType': 'LUNCH',
              'eatenAt': DateTime.now().toUtc().toIso8601String(),
              'menuText': '비빔밥',
              'carbsG': null,
              'carbsLevel': null,
              'source': 'APP',
              'needsMenu': false,
              'pair': null,
              'version': 0,
            },
          ],
        }),
      );
      await pumpApp(tester);
      await tester.tap(find.descendant(of: find.byKey(const Key('bottom-nav')), matching: find.text('기록')));
      await tester.pumpAndSettle();

      await tester.tap(find.text('점심 식사'));
      await tester.pumpAndSettle();

      expect(find.text('식사 고치기'), findsOneWidget);
      expect(find.text('비빔밥'), findsOneWidget);
    });

    testWidgets('마이에서 로그아웃하면 로그인 화면으로 간다', (tester) async {
      await pumpApp(tester);
      await tester.tap(find.descendant(of: find.byKey(const Key('bottom-nav')), matching: find.text('마이')));
      await tester.pumpAndSettle();

      await tester.scrollUntilVisible(
        find.byKey(const Key('sign-out')),
        100,
        scrollable: find.descendant(of: find.byKey(const Key('screen-my')), matching: find.byType(Scrollable)).first,
      );
      await tester.ensureVisible(find.byKey(const Key('sign-out')));
      await tester.pumpAndSettle();
      await tester.tap(find.byKey(const Key('sign-out')));
      await tester.pumpAndSettle();

      expect(find.byKey(const Key('screen-login')), findsOneWidget);
      expect(store.tokens, isNull);
    });
  });

  testWidgets('처음 쓰는 사람: 개발용 로그인 → 동의 → 온보딩 → 오늘', (tester) async {
    when(() => authApi.login('fake-dev1')).thenAnswer((_) async => _tokens);
    when(() => userApi.requiredConsentsCompleted()).thenAnswer((_) async => false);
    when(() => userApi.consents()).thenAnswer((_) async => consentStatus(pending: ['TERMS'], none: true));
    when(() => userApi.saveConsents(any())).thenAnswer((_) async => true);
    when(() => userApi.onboardingCompleted()).thenAnswer((_) async => false);
    final profile = UserProfile.fromJson({
      'fastingTarget': {'min': 80, 'max': 130},
      'postMealTarget': {'min': 80, 'max': 180},
      'breakfastTime': '08:00:00',
      'lunchTime': '12:30:00',
      'dinnerTime': '19:00:00',
    });
    when(() => userApi.profile()).thenAnswer((_) async => profile);
    when(() => userApi.updateProfile(any())).thenAnswer((_) async => profile);
    when(() => userApi.completeOnboarding()).thenAnswer((_) async {});
    await pumpApp(tester);
    expect(find.byKey(const Key('screen-login')), findsOneWidget);

    await tester.tap(find.byKey(const Key('dev-login')));
    await tester.pumpAndSettle();
    expect(find.byKey(const Key('screen-consent')), findsOneWidget);

    final submit = find.byKey(const Key('consent-submit'));
    expect(
      tester.widget<FilledButton>(find.descendant(of: submit, matching: find.byType(FilledButton))).onPressed,
      isNull,
    );

    await tester.tap(find.byKey(const Key('consent-all')));
    await tester.pumpAndSettle();
    await tester.tap(submit);
    await tester.pumpAndSettle();

    expect(find.byKey(const Key('screen-onboarding')), findsOneWidget);
    for (final key in ['onboarding-next', 'onboarding-next', 'medication-no', 'notify-later', 'onboarding-start']) {
      await tester.tap(find.byKey(Key(key)));
      await tester.pumpAndSettle();
    }

    expect(find.byKey(const Key('screen-today')), findsOneWidget);
    verify(() => userApi.completeOnboarding()).called(1);
    final saved = verify(() => userApi.saveConsents(captureAny())).captured.single as ConsentForm;
    expect(saved.allChecked, isTrue);
  });
}
