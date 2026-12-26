import 'package:dio/dio.dart';

import '../../core/api/call_api.dart';
import 'token_store.dart';

/// 인증 API. 로그인 · 갱신은 Access 토큰 없이 보내고([plain]), 로그아웃은 Access가 필요하다([authed]).
class AuthApi {
  AuthApi({required this._plain, required this._authed});

  final Dio _plain;
  final Dio _authed;

  /// 개발용 가짜 토큰(`fake-{id}`)은 kakao 경로로 보낸다 (서버는 local · dev에서만 받음)
  Future<Tokens> login(String socialToken, {String provider = 'kakao', String? nonce, String? authorizationCode}) =>
      callApi(() async {
        final response = await _plain.post<Map<String, dynamic>>(
          '/auth/$provider/login',
          data: {'socialToken': socialToken, 'nonce': ?nonce, 'authorizationCode': ?authorizationCode},
        );
        return _tokens(response.data!);
      });

  Future<Tokens> refresh(String refreshToken) => callApi(() async {
    final response = await _plain.post<Map<String, dynamic>>('/auth/refresh', data: {'refreshToken': refreshToken});
    return _tokens(response.data!);
  });

  Future<void> logout(String refreshToken) =>
      callApi(() => _authed.post<void>('/auth/logout', data: {'refreshToken': refreshToken}));

  static Tokens _tokens(Map<String, dynamic> json) =>
      Tokens(accessToken: json['accessToken'] as String, refreshToken: json['refreshToken'] as String);
}
