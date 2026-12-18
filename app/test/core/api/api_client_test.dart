import 'package:dio/dio.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:glucomate/core/api/api_client.dart';
import 'package:glucomate/features/auth/auth_providers.dart';
import 'package:glucomate/features/auth/session.dart';
import 'package:glucomate/features/auth/token_store.dart';

import '../../support/fake_server.dart';
import '../../support/memory_token_store.dart';

const _old = Tokens(accessToken: 'old-access', refreshToken: 'old-refresh');

/// 인터셉터를 직접 만들지 않고 앱이 쓰는 provider 연결 그대로 확인한다.
/// (갱신 · 세션 알림이 provider끼리 서로를 기다리는 순환에 빠지지 않는지)
void main() {
  late MemoryTokenStore store;
  late ProviderContainer container;

  ProviderContainer build(FakeServer server) {
    final c = ProviderContainer(overrides: [tokenStoreProvider.overrideWithValue(store)]);
    c.read(plainDioProvider).httpClientAdapter = server;
    c.read(dioProvider).httpClientAdapter = server;
    return c;
  }

  setUp(() => store = MemoryTokenStore(_old));
  tearDown(() => container.dispose());

  test('만료된 Access 토큰은 앱의 provider 연결 그대로 갱신하고 원래 요청을 다시 보낸다', () async {
    final server = FakeServer((request) async {
      if (request.path == '/auth/refresh') {
        return json(200, {'accessToken': 'new-access', 'refreshToken': 'new-refresh'});
      }
      return request.headers['Authorization'] == 'Bearer new-access'
          ? json(200, {'ok': true})
          : errorJson(401, 'AUTH_TOKEN_EXPIRED');
    });
    container = build(server);

    final response = await container.read(dioProvider).get<Map<String, dynamic>>('/timeline');

    expect(response.data, {'ok': true});
    expect(store.tokens?.accessToken, 'new-access');
    expect(server.requests.where((r) => r.path == '/auth/refresh'), hasLength(1));
  });

  test('갱신이 거절되면 토큰을 지우고 세션이 로그아웃 상태가 된다', () async {
    final server = FakeServer((request) async {
      if (request.path == '/auth/refresh') return errorJson(401, 'REFRESH_TOKEN_INVALID');
      return errorJson(401, 'AUTH_TOKEN_EXPIRED');
    });
    container = build(server);

    final session = container.read(sessionProvider);
    await pumpEventQueue();

    expect(session.status, SessionStatus.signedOut);
    expect(store.tokens, isNull);
    expect(server.requests.where((r) => r.path == '/auth/refresh'), hasLength(1));
  });

  test('세션이 만들어지기 전에 갱신이 거절돼도(신호를 들을 곳이 없음) 세션은 시작할 때 로그아웃 상태가 된다', () async {
    final server = FakeServer((request) async {
      if (request.path == '/auth/refresh') return errorJson(401, 'REFRESH_TOKEN_INVALID');
      return errorJson(401, 'AUTH_TOKEN_EXPIRED');
    });
    container = build(server);

    await expectLater(container.read(dioProvider).get<void>('/timeline'), throwsA(isA<DioException>()));
    final session = container.read(sessionProvider);
    await pumpEventQueue();

    expect(store.tokens, isNull);
    expect(session.status, SessionStatus.signedOut);
  });

  test('서버가 동의 필요(403)를 주면 세션이 동의 화면 상태가 된다', () async {
    final server = FakeServer((request) async {
      if (request.path == '/users/me/consents') return json(200, {'requiredCompleted': true, 'items': []});
      return errorJson(403, 'CONSENT_REQUIRED');
    });
    container = build(server);
    final session = container.read(sessionProvider);
    await pumpEventQueue();

    await expectLater(container.read(dioProvider).get<void>('/timeline'), throwsA(isA<DioException>()));

    expect(session.status, SessionStatus.needsConsent);
  });
}
