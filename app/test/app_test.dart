import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:glucomate/app.dart';
import 'package:glucomate/features/auth/auth_api.dart';
import 'package:glucomate/features/auth/auth_providers.dart';
import 'package:glucomate/features/auth/token_store.dart';
import 'package:glucomate/features/consent/consent_form.dart';
import 'package:glucomate/features/records/timeline.dart';
import 'package:glucomate/features/records/timeline_api.dart';
import 'package:glucomate/features/user/user_api.dart';
import 'package:material_ui/material_ui.dart';
import 'package:mocktail/mocktail.dart';

import 'support/memory_token_store.dart';

class _MockAuthApi extends Mock implements AuthApi {}

class _MockUserApi extends Mock implements UserApi {}

class _MockTimelineApi extends Mock implements TimelineApi {}

const _tokens = Tokens(accessToken: 'a', refreshToken: 'r');

void main() {
  late MemoryTokenStore store;
  late _MockAuthApi authApi;
  late _MockUserApi userApi;
  late _MockTimelineApi timelineApi;

  setUpAll(() {
    registerFallbackValue(const ConsentForm());
    registerFallbackValue(DateTime(2000));
  });

  setUp(() {
    store = MemoryTokenStore();
    authApi = _MockAuthApi();
    userApi = _MockUserApi();
    timelineApi = _MockTimelineApi();
    when(() => timelineApi.day(any())).thenAnswer(
      (_) async => TimelineDay.fromJson({'date': '2026-12-16', 'timezone': 'Asia/Seoul', 'fasting': null, 'items': []}),
    );
    when(() => userApi.timezone()).thenAnswer((_) async => 'Asia/Seoul');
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

    testWidgets('마이에서 로그아웃하면 로그인 화면으로 간다', (tester) async {
      await pumpApp(tester);
      await tester.tap(find.descendant(of: find.byKey(const Key('bottom-nav')), matching: find.text('마이')));
      await tester.pumpAndSettle();

      await tester.tap(find.byKey(const Key('sign-out')));
      await tester.pumpAndSettle();

      expect(find.byKey(const Key('screen-login')), findsOneWidget);
      expect(store.tokens, isNull);
    });
  });

  testWidgets('처음 쓰는 사람: 개발용 로그인 → 동의 → 오늘', (tester) async {
    when(() => authApi.login('fake-dev1')).thenAnswer((_) async => _tokens);
    when(() => userApi.requiredConsentsCompleted()).thenAnswer((_) async => false);
    when(() => userApi.saveConsents(any())).thenAnswer((_) async => true);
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

    expect(find.byKey(const Key('screen-today')), findsOneWidget);
    final saved = verify(() => userApi.saveConsents(captureAny())).captured.single as ConsentForm;
    expect(saved.allChecked, isTrue);
  });
}
