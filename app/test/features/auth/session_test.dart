import 'dart:async';

import 'package:flutter_test/flutter_test.dart';
import 'package:glucomate/core/api/api_exception.dart';
import 'package:glucomate/features/auth/auth_api.dart';
import 'package:glucomate/features/auth/session.dart';
import 'package:glucomate/features/auth/token_store.dart';
import 'package:glucomate/features/consent/consent_form.dart';
import 'package:glucomate/features/user/timezone_sync.dart';
import 'package:glucomate/features/user/user_api.dart';
import 'package:mocktail/mocktail.dart';

import '../../support/memory_token_store.dart';

class _MockAuthApi extends Mock implements AuthApi {}

class _MockUserApi extends Mock implements UserApi {}

class _MockTimezoneSync extends Mock implements TimezoneSync {}

const _tokens = Tokens(accessToken: 'a', refreshToken: 'r');

void main() {
  late MemoryTokenStore store;
  late _MockAuthApi authApi;
  late _MockUserApi userApi;
  late _MockTimezoneSync timezoneSync;
  late Session session;

  setUp(() {
    store = MemoryTokenStore();
    authApi = _MockAuthApi();
    userApi = _MockUserApi();
    timezoneSync = _MockTimezoneSync();
    when(() => timezoneSync.run()).thenAnswer((_) async {});
    when(() => userApi.onboardingCompleted()).thenAnswer((_) async => true);
    session = Session(store: store, authApi: authApi, userApi: userApi, timezoneSync: timezoneSync);
  });

  test('처음에는 확인 중이다', () {
    expect(session.status, SessionStatus.checking);
  });

  group('앱을 시작하면', () {
    test('저장된 토큰이 없으면 로그아웃 상태가 된다', () async {
      await session.start();

      expect(session.status, SessionStatus.signedOut);
      verifyNever(() => userApi.requiredConsentsCompleted());
    });

    test('토큰이 있고 필수 동의를 마쳤으면 준비 상태가 되고 타임존을 맞춘다', () async {
      store.tokens = _tokens;
      when(() => userApi.requiredConsentsCompleted()).thenAnswer((_) async => true);

      await session.start();

      expect(session.status, SessionStatus.ready);
      verify(() => timezoneSync.run()).called(1);
    });

    test('토큰이 있고 필수 동의를 하지 않았으면 동의 필요 상태가 되고, 타임존은 맞추지 않는다', () async {
      store.tokens = _tokens;
      when(() => userApi.requiredConsentsCompleted()).thenAnswer((_) async => false);

      await session.start();

      expect(session.status, SessionStatus.needsConsent);
      verifyNever(() => timezoneSync.run());
    });

    test('동의 확인이 네트워크 오류면 준비 상태로 둔다 (동의가 없으면 서버가 403으로 다시 알려 줌)', () async {
      store.tokens = _tokens;
      when(() => userApi.requiredConsentsCompleted()).thenThrow(const NetworkException());

      await session.start();

      expect(session.status, SessionStatus.ready);
    });

    test('동의 확인 중 세션이 만료돼 토큰이 지워졌으면 로그아웃 상태가 된다', () async {
      store.tokens = _tokens;
      when(() => userApi.requiredConsentsCompleted()).thenAnswer((_) async {
        await store.clear(); // 인터셉터가 갱신 실패로 토큰을 지움
        throw const ServerException(statusCode: 401, code: 'REFRESH_TOKEN_INVALID', message: '다시 로그인해 주세요.');
      });

      await session.start();

      expect(session.status, SessionStatus.signedOut);
    });
  });

  group('남은 온보딩', () {
    test('필수 동의를 마쳤지만 온보딩 전이면 온보딩 필요 상태가 되고 타임존을 맞춘다', () async {
      store.tokens = _tokens;
      when(() => userApi.requiredConsentsCompleted()).thenAnswer((_) async => true);
      when(() => userApi.onboardingCompleted()).thenAnswer((_) async => false);

      await session.start();

      expect(session.status, SessionStatus.needsOnboarding);
      verify(() => timezoneSync.run()).called(1);
    });

    test('동의를 저장했는데 온보딩 전이면 온보딩 필요 상태가 된다', () async {
      store.tokens = _tokens;
      final form = const ConsentForm().toggleAll();
      when(() => userApi.saveConsents(form)).thenAnswer((_) async => true);
      when(() => userApi.onboardingCompleted()).thenAnswer((_) async => false);

      await session.submitConsents(form);

      expect(session.status, SessionStatus.needsOnboarding);
    });

    test('온보딩 확인이 네트워크 오류면 준비 상태로 둔다', () async {
      store.tokens = _tokens;
      when(() => userApi.requiredConsentsCompleted()).thenAnswer((_) async => true);
      when(() => userApi.onboardingCompleted()).thenThrow(const NetworkException());

      await session.start();

      expect(session.status, SessionStatus.ready);
    });

    test('온보딩을 마치면 서버에 알리고 준비 상태가 된다', () async {
      store.tokens = _tokens;
      when(() => userApi.requiredConsentsCompleted()).thenAnswer((_) async => true);
      when(() => userApi.onboardingCompleted()).thenAnswer((_) async => false);
      when(() => userApi.completeOnboarding()).thenAnswer((_) async {});
      await session.start();

      await session.completeOnboarding();

      verify(() => userApi.completeOnboarding()).called(1);
      expect(session.status, SessionStatus.ready);
    });
  });

  group('로그인', () {
    test('성공하면 토큰을 저장하고 동의 여부를 확인한다', () async {
      when(() => authApi.login('fake-dev1')).thenAnswer((_) async => _tokens);
      when(() => userApi.requiredConsentsCompleted()).thenAnswer((_) async => false);

      await session.signIn('fake-dev1');

      expect(store.tokens, _tokens);
      expect(session.status, SessionStatus.needsConsent);
    });

    test('실패하면 로그아웃 상태로 남고 예외를 화면에 넘긴다', () async {
      await session.start();
      when(() => authApi.login(any()))
          .thenThrow(const ServerException(statusCode: 401, code: 'SOCIAL_LOGIN_FAILED', message: '소셜 로그인에 실패했어요.'));

      await expectLater(session.signIn('fake-dev1'), throwsA(isA<ServerException>()));
      expect(session.status, SessionStatus.signedOut);
      expect(store.tokens, isNull);
    });
  });

  test('동의를 저장해 필수 동의가 끝나면 준비 상태가 되고 타임존을 맞춘다', () async {
    store.tokens = _tokens;
    final form = const ConsentForm().toggleAll();
    when(() => userApi.saveConsents(form)).thenAnswer((_) async => true);

    await session.submitConsents(form);

    expect(session.status, SessionStatus.ready);
    verify(() => timezoneSync.run()).called(1);
  });

  test('서버가 동의가 필요하다고 하면 동의 필요 상태가 된다', () async {
    store.tokens = _tokens;
    when(() => userApi.requiredConsentsCompleted()).thenAnswer((_) async => true);
    await session.start();

    session.consentRequired();

    expect(session.status, SessionStatus.needsConsent);
  });

  test('세션이 만료되면 로그아웃 상태가 된다', () async {
    store.tokens = _tokens;
    when(() => userApi.requiredConsentsCompleted()).thenAnswer((_) async => true);
    await session.start();

    session.expired();

    expect(session.status, SessionStatus.signedOut);
  });

  test('로그아웃은 서버 요청이 실패해도 토큰을 지우고 로그아웃 상태가 된다', () async {
    store.tokens = _tokens;
    when(() => authApi.logout('r')).thenThrow(const NetworkException());

    await session.signOut();

    expect(store.tokens, isNull);
    expect(session.status, SessionStatus.signedOut);
  });

  test('상태가 바뀌면 듣는 쪽(라우터)에 알린다', () async {
    var notified = 0;
    session.addListener(() => notified++);

    await session.start();

    expect(notified, 1);
  });

  group('탈퇴하면', () {
    test('서버에서 지운 뒤 기기의 기록 · 토큰을 지우고 로그아웃 상태가 된다', () async {
      final calls = <String>[];
      session = Session(
        store: store,
        authApi: authApi,
        userApi: userApi,
        timezoneSync: timezoneSync,
        afterWithdraw: () async => calls.add('device'),
      );
      store.tokens = _tokens;
      when(() => userApi.withdraw()).thenAnswer((_) async => calls.add('server'));

      await session.withdraw();

      expect(calls, ['server', 'device']);
      expect(store.tokens, isNull);
      expect(session.status, SessionStatus.signedOut);
      verifyNever(() => authApi.logout(any()));
    });

    test('서버가 실패하면 아무것도 지우지 않고 오류를 던진다', () async {
      var cleared = false;
      session = Session(
        store: store,
        authApi: authApi,
        userApi: userApi,
        timezoneSync: timezoneSync,
        afterWithdraw: () async => cleared = true,
      );
      store.tokens = _tokens;
      when(() => userApi.withdraw()).thenThrow(const NetworkException());

      await expectLater(session.withdraw(), throwsA(isA<NetworkException>()));

      expect(cleared, isFalse);
      expect(store.tokens, _tokens);
    });

    test('기기 기록 지우기가 실패해도 로그아웃 상태가 된다', () async {
      session = Session(
        store: store,
        authApi: authApi,
        userApi: userApi,
        timezoneSync: timezoneSync,
        afterWithdraw: () async => throw Exception('db'),
      );
      store.tokens = _tokens;
      when(() => userApi.withdraw()).thenAnswer((_) async {});

      await session.withdraw();

      expect(store.tokens, isNull);
      expect(session.status, SessionStatus.signedOut);
    });
  });

  group('기기 등록', () {
    test('준비 상태가 되면 기기를 등록하고, 로그아웃하면 토큰을 지우기 전에 기기를 지운다', () async {
      final calls = <String>[];
      session = Session(
        store: store,
        authApi: authApi,
        userApi: userApi,
        timezoneSync: timezoneSync,
        onReady: () async => calls.add('register'),
        beforeSignOut: () async => calls.add('unregister:${store.tokens != null}'),
      );
      store.tokens = _tokens;
      when(() => userApi.requiredConsentsCompleted()).thenAnswer((_) async => true);
      when(() => authApi.logout(any())).thenAnswer((_) async {});

      await session.start();
      await session.signOut();

      expect(calls, ['register', 'unregister:true']);
    });

    test('기기 지우기가 실패하거나 끝나지 않아도 로그아웃은 된다', () async {
      for (final hook in <Future<void> Function()>[
        () async => throw Exception('offline'),
        () => Completer<void>().future,
      ]) {
        session = Session(
          store: store,
          authApi: authApi,
          userApi: userApi,
          timezoneSync: timezoneSync,
          beforeSignOut: hook,
          beforeSignOutTimeout: const Duration(milliseconds: 10),
        );
        store.tokens = _tokens;
        when(() => authApi.logout(any())).thenAnswer((_) async {});

        await session.signOut();

        expect(store.tokens, isNull);
        expect(session.status, SessionStatus.signedOut);
      }
    });
  });

  test('소셜 로그인은 고른 제공자 경로로 보낸다', () async {
    when(() => authApi.login('g-token', provider: 'google')).thenAnswer((_) async => _tokens);
    when(() => userApi.requiredConsentsCompleted()).thenAnswer((_) async => true);

    await session.signIn('g-token', provider: 'google');

    verify(() => authApi.login('g-token', provider: 'google')).called(1);
    expect(session.status, SessionStatus.ready);
  });

  test('로그아웃 · 탈퇴한 뒤에는 소셜 SDK의 로그인도 지운다', () async {
    var cleared = 0;
    final withSocial = Session(
      store: store,
      authApi: authApi,
      userApi: userApi,
      timezoneSync: timezoneSync,
      afterSignOut: () async => cleared++,
    );
    when(() => authApi.logout(any())).thenAnswer((_) async {});
    when(() => userApi.withdraw()).thenAnswer((_) async {});
    store.tokens = _tokens;

    await withSocial.signOut();
    await withSocial.withdraw();

    expect(cleared, 2);
  });

  test('소셜 SDK 로그인 지우기가 바로 던져도 로그아웃은 끝난다', () async {
    final withSocial = Session(
      store: store,
      authApi: authApi,
      userApi: userApi,
      timezoneSync: timezoneSync,
      afterSignOut: () => throw StateError('sdk'),
    );
    when(() => authApi.logout(any())).thenAnswer((_) async {});
    store.tokens = _tokens;

    await withSocial.signOut();

    expect(withSocial.status, SessionStatus.signedOut);
  });
}
