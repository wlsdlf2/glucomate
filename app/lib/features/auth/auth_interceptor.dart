import 'dart:async';

import 'package:dio/dio.dart';

import '../../core/api/api_exception.dart';
import 'token_store.dart';

/// Access 토큰을 붙이고, 만료되면 갱신한 뒤 다시 보낸다.
///
/// 서버는 Refresh를 한 번 쓰면 바꾸고(회전) 옛것이 다시 오면 막는다(`REFRESH_TOKEN_REUSED`).
/// 그래서 여러 요청이 동시에 만료돼도 갱신은 한 번만 하고 나머지는 그 결과를 기다린다.
class AuthInterceptor extends Interceptor {
  AuthInterceptor({
    required this._dio,
    required this._store,
    required this._refresh,
    required this._onSessionExpired,
    required this._onConsentRequired,
  });

  static const _retriedKey = 'auth.retried';

  final Dio _dio;
  final TokenStore _store;
  final Future<Tokens> Function(String refreshToken) _refresh;
  final void Function() _onSessionExpired;
  final void Function() _onConsentRequired;

  /// 진행 중인 갱신. 끝나면 비운다
  Future<Tokens>? _refreshing;

  @override
  Future<void> onRequest(RequestOptions options, RequestInterceptorHandler handler) async {
    final tokens = await _store.read();
    if (tokens != null) options.headers['Authorization'] = 'Bearer ${tokens.accessToken}';
    handler.next(options);
  }

  @override
  Future<void> onError(DioException err, ErrorInterceptorHandler handler) async {
    final status = err.response?.statusCode;
    final code = _errorCode(err.response?.data);

    if (status == 403 && code == 'CONSENT_REQUIRED') {
      _onConsentRequired();
      return handler.next(err);
    }
    if (status != 401) return handler.next(err);

    if (code != 'AUTH_TOKEN_EXPIRED') {
      await _expireSession();
      return handler.next(err);
    }
    if (err.requestOptions.extra[_retriedKey] == true) return handler.next(err);

    final Tokens fresh;
    try {
      await _store.reload();
      final current = await _store.read();
      if (current == null) return handler.next(err);
      // 이 요청이 나간 뒤 다른 요청이 이미 갱신했으면 새 토큰으로 다시 보내기만 한다
      fresh = _sentAccessToken(err.requestOptions) != current.accessToken
          ? current
          : await (_refreshing ??= _refreshOnce(current.refreshToken));
    } on CancelledException {
      // 세션이 끝난 뒤의 요청: 화면에 오류로 보이지 않게 취소로 끝낸다
      return handler.next(DioException(requestOptions: err.requestOptions, type: DioExceptionType.cancel));
    } on ApiException {
      return handler.next(err);
    }

    final retry = err.requestOptions.copyWith(
      extra: {...err.requestOptions.extra, _retriedKey: true},
      headers: {...err.requestOptions.headers, 'Authorization': 'Bearer ${fresh.accessToken}'},
    );
    try {
      handler.resolve(await _dio.fetch<dynamic>(retry));
    } on DioException catch (e) {
      handler.next(e);
    }
  }

  Future<Tokens> _refreshOnce(String refreshToken) async {
    try {
      final tokens = await _refresh(refreshToken);
      // 갱신을 기다리는 사이 로그아웃했거나 토큰이 바뀌었으면 결과를 버린다 (지운 토큰이 되살아나지 않게)
      if ((await _store.read())?.refreshToken != refreshToken) throw const CancelledException();
      await _store.save(tokens);
      return tokens;
    } on ServerException catch (e) {
      // 갱신이 거절됨(REFRESH_TOKEN_INVALID · REUSED): 다시 로그인해야 한다. 네트워크 오류면 토큰을 그대로 둔다
      if (e.statusCode == 401) await _expireSession();
      rethrow;
    } finally {
      _refreshing = null;
    }
  }

  Future<void> _expireSession() async {
    await _store.clear();
    _onSessionExpired();
  }

  static String? _sentAccessToken(RequestOptions options) {
    final header = options.headers['Authorization'];
    return header is String && header.startsWith('Bearer ') ? header.substring(7) : null;
  }

  static String? _errorCode(Object? body) => body is Map && body['code'] is String ? body['code'] as String : null;
}
