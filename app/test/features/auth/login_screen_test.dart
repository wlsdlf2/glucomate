import 'package:flutter_test/flutter_test.dart';
import 'package:glucomate/core/api/api_exception.dart';
import 'package:glucomate/features/auth/auth_providers.dart';
import 'package:glucomate/features/auth/session.dart';
import 'package:glucomate/features/auth/social_sign_in.dart';
import 'package:glucomate/features/login/login_screen.dart';
import 'package:material_ui/material_ui.dart';
import 'package:mocktail/mocktail.dart';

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
    when(() => session.signIn(any(), provider: any(named: 'provider'))).thenAnswer((_) async {});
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
    when(() => social.token(SocialProvider.kakao)).thenAnswer((_) async => 'k-token');
    when(() => social.token(SocialProvider.google)).thenAnswer((_) async => 'g-token');
    await pump(tester);

    await tap(tester, 'login-kakao');
    await tap(tester, 'login-google');

    verify(() => session.signIn('k-token', provider: 'kakao')).called(1);
    verify(() => session.signIn('g-token', provider: 'google')).called(1);
  });

  testWidgets('취소하면 아무것도 하지 않고 화면에 남는다', (tester) async {
    when(() => social.token(any())).thenAnswer((_) async => null);
    await pump(tester);

    await tap(tester, 'login-kakao');

    verifyNever(() => session.signIn(any(), provider: any(named: 'provider')));
    expect(find.byType(SnackBar), findsNothing);
  });

  testWidgets('로그인 창이 실패하면 안내하고 다시 누를 수 있다', (tester) async {
    when(() => social.token(any())).thenThrow(Exception('sdk'));
    await pump(tester);

    await tap(tester, 'login-google');
    expect(find.text('로그인하지 못했어요. 다시 시도해 주세요.'), findsOneWidget);
    await tap(tester, 'login-google');

    verify(() => social.token(SocialProvider.google)).called(2);
  });

  testWidgets('서버 로그인이 실패하면 SDK 로그인을 지워 다음에 계정을 다시 고르게 한다', (tester) async {
    when(() => social.token(any())).thenAnswer((_) async => 'token');
    when(() => social.signOut()).thenAnswer((_) async {});
    when(() => session.signIn(any(), provider: any(named: 'provider'))).thenThrow(const NetworkException());
    await pump(tester);

    await tap(tester, 'login-google');

    verify(() => social.signOut()).called(1);
    expect(find.text('인터넷 연결을 확인해 주세요.'), findsOneWidget);
  });
}
