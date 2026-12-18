import 'dart:async';

import 'package:dio/dio.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:glucomate/core/api/api_exception.dart';
import 'package:glucomate/features/auth/auth_interceptor.dart';
import 'package:glucomate/features/auth/token_store.dart';

import '../../support/fake_server.dart';
import '../../support/memory_token_store.dart';

const _old = Tokens(accessToken: 'old-access', refreshToken: 'old-refresh');
const _new = Tokens(accessToken: 'new-access', refreshToken: 'new-refresh');

void main() {
  late MemoryTokenStore store;
  late FakeServer server;
  late int refreshCalls;
  late int sessionExpiredCalls;
  late int consentRequiredCalls;

  /// 'Bearer new-access'만 통과시키고, 'Bearer old-access'는 만료로 답하는 서버
  FakeServer acceptsOnlyNewToken() => FakeServer((request) async {
    return switch (request.headers['Authorization']) {
      'Bearer new-access' => json(200, {'ok': true}),
      'Bearer old-access' => errorJson(401, 'AUTH_TOKEN_EXPIRED'),
      _ => errorJson(401, 'UNAUTHORIZED'),
    };
  });

  Dio build({required Future<Tokens> Function(String refreshToken) refresh}) {
    final dio = Dio(BaseOptions(baseUrl: 'http://test'))
      ..httpClientAdapter = server;
    dio.interceptors.add(
      AuthInterceptor(
        dio: dio,
        store: store,
        refresh: (refreshToken) {
          refreshCalls++;
          return refresh(refreshToken);
        },
        onSessionExpired: () => sessionExpiredCalls++,
        onConsentRequired: () => consentRequiredCalls++,
      ),
    );
    return dio;
  }

  setUp(() {
    store = MemoryTokenStore(_old);
    refreshCalls = 0;
    sessionExpiredCalls = 0;
    consentRequiredCalls = 0;
  });

  test('저장된 Access 토큰을 Authorization 헤더에 붙인다', () async {
    store.tokens = _new;
    server = acceptsOnlyNewToken();
    final dio = build(refresh: (_) async => _new);

    await dio.get('/data');

    expect(
      server.requests.single.headers['Authorization'],
      'Bearer new-access',
    );
  });

  test('토큰이 없으면 Authorization 헤더를 붙이지 않는다', () async {
    store.tokens = null;
    server = FakeServer((_) async => json(200, {}));
    final dio = build(refresh: (_) async => _new);

    await dio.get('/data');

    expect(
      server.requests.single.headers.containsKey('Authorization'),
      isFalse,
    );
  });

  group('Access 토큰이 만료되면 (401 AUTH_TOKEN_EXPIRED)', () {
    test('저장된 Refresh로 갱신하고, 새 토큰을 저장한 뒤 원래 요청을 다시 보낸다', () async {
      server = acceptsOnlyNewToken();
      String? usedRefresh;
      final dio = build(
        refresh: (refreshToken) async {
          usedRefresh = refreshToken;
          return _new;
        },
      );

      final response = await dio.get('/data');

      expect(response.statusCode, 200);
      expect(usedRefresh, 'old-refresh');
      expect(store.tokens, _new);
      expect(server.requests.map((r) => r.headers['Authorization']), [
        'Bearer old-access',
        'Bearer new-access',
      ]);
    });

    test('여러 요청이 동시에 만료돼도 갱신은 한 번만 한다 (Refresh 재사용으로 로그아웃되지 않게)', () async {
      server = acceptsOnlyNewToken();
      final gate = Completer<void>();
      final dio = build(
        refresh: (_) async {
          await gate.future; // 갱신이 끝나기 전에 다른 요청들도 만료 응답을 받게 한다
          return _new;
        },
      );

      final responses = Future.wait([
        dio.get('/data'),
        dio.get('/data'),
        dio.get('/data'),
      ]);
      await Future<void>.delayed(Duration.zero);
      gate.complete();

      expect((await responses).map((r) => r.statusCode), [200, 200, 200]);
      expect(refreshCalls, 1);
    });

    test('다른 요청이 이미 갱신했으면 갱신하지 않고 새 토큰으로 다시 보낸다', () async {
      server = FakeServer((request) async {
        if (request.headers['Authorization'] == 'Bearer old-access') {
          store.tokens = _new; // 이 요청이 나가 있는 동안 다른 요청이 갱신을 마침
          return errorJson(401, 'AUTH_TOKEN_EXPIRED');
        }
        return json(200, {});
      });
      final dio = build(refresh: (_) async => _new);

      await dio.get('/data');

      expect(refreshCalls, 0);
      expect(
        server.requests.last.headers['Authorization'],
        'Bearer new-access',
      );
    });

    test('다시 보낸 요청도 만료로 오면 더 갱신하지 않는다 (무한 반복 방지)', () async {
      server = FakeServer((_) async => errorJson(401, 'AUTH_TOKEN_EXPIRED'));
      final dio = build(refresh: (_) async => _new);

      await expectLater(dio.get('/data'), throwsA(isA<DioException>()));
      expect(refreshCalls, 1);
      expect(server.requests, hasLength(2));
    });

    for (final code in ['REFRESH_TOKEN_INVALID', 'REFRESH_TOKEN_REUSED']) {
      test('갱신이 $code로 거절되면 토큰을 지우고 세션 만료를 알린다', () async {
        server = acceptsOnlyNewToken();
        final dio = build(
          refresh: (_) async => throw ServerException(
            statusCode: 401,
            code: code,
            message: '다시 로그인해 주세요.',
          ),
        );

        await expectLater(dio.get('/data'), throwsA(isA<DioException>()));
        expect(store.tokens, isNull);
        expect(sessionExpiredCalls, 1);
      });
    }

    test('갱신하는 사이 로그아웃해 토큰이 지워졌으면 갱신 결과를 저장하지 않는다', () async {
      server = acceptsOnlyNewToken();
      final refreshStarted = Completer<void>();
      final gate = Completer<void>();
      final dio = build(
        refresh: (_) async {
          refreshStarted.complete();
          await gate.future;
          return _new;
        },
      );

      final request = dio.get('/data');
      await refreshStarted.future;
      await store.clear(); // 갱신 응답을 기다리는 사이 로그아웃
      gate.complete();

      await expectLater(request, throwsA(isA<DioException>()));
      expect(store.tokens, isNull);
      expect(sessionExpiredCalls, 0);
      expect(server.requests, hasLength(1));
    });

    test('갱신 중 네트워크 오류면 토큰을 지우지 않는다 (오프라인에서 로그아웃되지 않게)', () async {
      server = acceptsOnlyNewToken();
      final dio = build(refresh: (_) async => throw const NetworkException());

      await expectLater(dio.get('/data'), throwsA(isA<DioException>()));
      expect(store.tokens, _old);
      expect(sessionExpiredCalls, 0);
    });
  });

  test('만료가 아닌 401(UNAUTHORIZED)은 갱신하지 않고 세션 만료를 알린다', () async {
    server = FakeServer((_) async => errorJson(401, 'UNAUTHORIZED'));
    final dio = build(refresh: (_) async => _new);

    await expectLater(dio.get('/data'), throwsA(isA<DioException>()));
    expect(refreshCalls, 0);
    expect(store.tokens, isNull);
    expect(sessionExpiredCalls, 1);
  });

  test('403 CONSENT_REQUIRED면 동의가 필요하다고 알린다', () async {
    server = FakeServer((_) async => errorJson(403, 'CONSENT_REQUIRED'));
    final dio = build(refresh: (_) async => _new);

    await expectLater(dio.get('/data'), throwsA(isA<DioException>()));
    expect(consentRequiredCalls, 1);
    expect(store.tokens, _old);
  });
}
