import 'dart:async';

import 'package:flutter_test/flutter_test.dart';
import 'package:glucomate/core/api/api_exception.dart';
import 'package:glucomate/features/auth/auth_providers.dart';
import 'package:glucomate/features/auth/session.dart';
import 'package:glucomate/features/auth/social_sign_in.dart';
import 'package:glucomate/features/login/kakao_symbol.dart';
import 'package:glucomate/features/login/login_screen.dart';
import 'package:material_ui/material_ui.dart';
import 'package:mocktail/mocktail.dart';
import 'package:sign_in_with_apple/sign_in_with_apple.dart';

import '../../support/screen_harness.dart';

class _MockSession extends Mock implements Session {}

class _MockSocial extends Mock implements SocialSignIn {}

void main() {
  late _MockSession session;
  late _MockSocial social;

  setUpAll(() => registerFallbackValue(SocialProvider.kakao));

  setUp(() {
    session = _MockSession();
    social = _MockSocial();
    when(
      () => session.signIn(
        any(),
        provider: any(named: 'provider'),
        authorizationCode: any(named: 'authorizationCode'),
        nonce: any(named: 'nonce'),
      ),
    ).thenAnswer((_) async {});
  });

  Future<void> pump(WidgetTester tester) => pumpScreen(
    tester,
    const LoginScreen(),
    overrides: [
      sessionProvider.overrideWithValue(session),
      socialSignInProvider.overrideWithValue(social),
      devLoginProvider.overrideWithValue(false),
    ],
  );

  Future<void> tap(WidgetTester tester, String key) async {
    await tester.tap(find.byKey(Key(key)));
    await tester.pumpAndSettle();
  }

  testWidgets('카카오 · Google 버튼을 보이고, 받은 토큰을 그 경로로 로그인한다', (tester) async {
    when(() => social.credential(SocialProvider.kakao)).thenAnswer((_) async => const SocialCredential('k-token'));
    when(() => social.credential(SocialProvider.google))
        .thenAnswer((_) async => const SocialCredential('g-token', nonce: 'g-nonce'));
    await pump(tester);

    await tap(tester, 'login-kakao');
    await tap(tester, 'login-google');

    verify(() => session.signIn('k-token', provider: 'kakao')).called(1);
    verify(() => session.signIn('g-token', provider: 'google', nonce: 'g-nonce')).called(1);
  });

  testWidgets('카카오 · Google 버튼은 각 사의 문구 · 색 · 로고를 따른다', (tester) async {
    await pump(tester);

    FilledButton button(String key) => tester.widget<FilledButton>(find.byKey(Key(key)));
    expect(find.text('카카오 로그인'), findsOneWidget);
    expect(button('login-kakao').style?.backgroundColor?.resolve({}), const Color(0xFFFEE500));
    expect(button('login-google').style?.backgroundColor?.resolve({}), const Color(0xFFFFFFFF));
    expect(find.descendant(of: find.byKey(const Key('login-google')), matching: find.byType(Image)), findsOneWidget);
    expect(
      find.descendant(of: find.byKey(const Key('login-kakao')), matching: find.byType(KakaoSymbol)),
      findsOneWidget,
    );
  });

  testWidgets('iOS의 Apple 버튼은 Apple 로고가 있는 버튼이다', (tester) async {
    await pump(tester);

    expect(find.byType(SignInWithAppleButton), findsOneWidget);
  }, variant: TargetPlatformVariant.only(TargetPlatform.iOS));

  testWidgets('Apple 로그인 중에는 진행 표시를 보이고 다른 버튼을 누를 수 없다', (tester) async {
    final pending = Completer<SocialCredential?>();
    when(() => social.credential(SocialProvider.apple)).thenAnswer((_) => pending.future);
    await pump(tester);

    await tester.tap(find.byKey(const Key('login-apple')));
    await tester.pump();

    expect(find.byType(SignInWithAppleButton), findsNothing);
    expect(find.byType(CircularProgressIndicator), findsOneWidget);
    expect(tester.widget<FilledButton>(find.byKey(const Key('login-kakao'))).onPressed, isNull);

    pending.complete(null);
    await tester.pumpAndSettle();
  }, variant: TargetPlatformVariant.only(TargetPlatform.iOS));

  testWidgets('다른 로그인 중에는 Apple 버튼을 눌러도 시작하지 않는다', (tester) async {
    final pending = Completer<SocialCredential?>();
    when(() => social.credential(SocialProvider.kakao)).thenAnswer((_) => pending.future);
    await pump(tester);

    await tester.tap(find.byKey(const Key('login-kakao')));
    await tester.pump();
    await tester.tap(find.byKey(const Key('login-apple')));
    await tester.pump();

    verifyNever(() => social.credential(SocialProvider.apple));

    pending.complete(null);
    await tester.pumpAndSettle();
  }, variant: TargetPlatformVariant.only(TargetPlatform.iOS));

  testWidgets('Android에는 Apple 버튼이 없다', (tester) async {
    await pump(tester);

    expect(find.byKey(const Key('login-apple')), findsNothing);
  }, variant: TargetPlatformVariant.only(TargetPlatform.android));

  testWidgets('iOS에서는 Apple 버튼으로 authorizationCode까지 보낸다', (tester) async {
    when(() => social.credential(SocialProvider.apple))
        .thenAnswer((_) async => const SocialCredential('a-token', authorizationCode: 'a-code', nonce: 'a-nonce'));
    await pump(tester);

    await tap(tester, 'login-apple');

    verify(() => session.signIn('a-token', provider: 'apple', authorizationCode: 'a-code', nonce: 'a-nonce')).called(1);
  }, variant: TargetPlatformVariant.only(TargetPlatform.iOS));

  testWidgets('취소하면 아무것도 하지 않고 화면에 남는다', (tester) async {
    when(() => social.credential(any())).thenAnswer((_) async => null);
    await pump(tester);

    await tap(tester, 'login-kakao');

    verifyNever(
      () => session.signIn(
        any(),
        provider: any(named: 'provider'),
        authorizationCode: any(named: 'authorizationCode'),
        nonce: any(named: 'nonce'),
      ),
    );
    expect(find.byType(SnackBar), findsNothing);
  });

  testWidgets('로그인 창이 실패하면 안내하고 다시 누를 수 있다', (tester) async {
    when(() => social.credential(any())).thenThrow(Exception('sdk'));
    await pump(tester);

    await tap(tester, 'login-google');
    expect(find.text('로그인하지 못했어요. 다시 시도해 주세요.'), findsOneWidget);
    await tap(tester, 'login-google');

    verify(() => social.credential(SocialProvider.google)).called(2);
  });

  testWidgets('서버 로그인이 실패하면 SDK 로그인을 지워 다음에 계정을 다시 고르게 한다', (tester) async {
    when(() => social.credential(any())).thenAnswer((_) async => const SocialCredential('token'));
    when(() => social.signOut()).thenAnswer((_) async {});
    when(
      () => session.signIn(
        any(),
        provider: any(named: 'provider'),
        authorizationCode: any(named: 'authorizationCode'),
        nonce: any(named: 'nonce'),
      ),
    ).thenThrow(const NetworkException());
    await pump(tester);

    await tap(tester, 'login-google');

    verify(() => social.signOut()).called(1);
    expect(find.text('인터넷 연결을 확인해 주세요.'), findsOneWidget);
  });
}
