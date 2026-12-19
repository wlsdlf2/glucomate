import 'dart:async';

import 'package:flutter/foundation.dart';

import '../../core/api/api_exception.dart';
import '../consent/consent_form.dart';
import '../user/timezone_sync.dart';
import '../user/user_api.dart';
import 'auth_api.dart';
import 'token_store.dart';

enum SessionStatus {
  /// 앱 시작 직후 토큰 · 동의를 확인하는 중
  checking,
  signedOut,

  /// 로그인했지만 필수 동의를 하지 않음
  needsConsent,
  ready,
}

/// 로그인 · 동의 상태. 라우터가 듣고 화면을 옮긴다.
class Session extends ChangeNotifier {
  Session({
    required this._store,
    required this._authApi,
    required this._userApi,
    required this._timezoneSync,
    this.onReady,
    this.beforeSignOut,
    this.beforeSignOutTimeout = const Duration(seconds: 3),
  });

  /// 기기 지우기가 오래 걸려도(오프라인 등) 로그아웃은 이만큼만 기다린다
  final Duration beforeSignOutTimeout;

  /// 준비 상태가 될 때마다 (기기 토큰 등록)
  final Future<void> Function()? onReady;

  /// 로그아웃할 때 토큰을 지우기 전에 (기기 토큰 지우기, 인증이 필요해서)
  final Future<void> Function()? beforeSignOut;

  final TokenStore _store;
  final AuthApi _authApi;
  final UserApi _userApi;
  final TimezoneSync _timezoneSync;

  SessionStatus _status = SessionStatus.checking;
  SessionStatus get status => _status;

  Future<void> start() async {
    if (await _store.read() == null) return _set(SessionStatus.signedOut);
    await _checkConsents();
  }

  /// 실패하면 [ApiException]을 그대로 던진다 (화면이 안내)
  Future<void> signIn(String socialToken) async {
    await _store.save(await _authApi.login(socialToken));
    await _checkConsents();
  }

  Future<void> submitConsents(ConsentForm form) async {
    (await _userApi.saveConsents(form)) ? _ready() : _set(SessionStatus.needsConsent);
  }

  /// 서버가 403 CONSENT_REQUIRED를 줌 (필수 동의 이력이 없음)
  void consentRequired() {
    if (_status != SessionStatus.signedOut) _set(SessionStatus.needsConsent);
  }

  /// 토큰 갱신이 거절됨
  void expired() => _set(SessionStatus.signedOut);

  /// 서버 로그아웃이 실패해도(오프라인 등) 기기의 토큰은 지운다
  Future<void> signOut() async {
    final tokens = await _store.read();
    if (tokens != null && beforeSignOut != null) {
      try {
        await beforeSignOut!().timeout(beforeSignOutTimeout);
      } catch (_) {
        // 기기 지우기가 실패하거나 늦어도 로그아웃은 막지 않는다
      }
    }
    if (tokens != null) {
      try {
        await _authApi.logout(tokens.refreshToken);
      } on ApiException {
        // 서버의 Refresh는 만료되면 저절로 못 쓰게 된다
      }
    }
    await _store.clear();
    _set(SessionStatus.signedOut);
  }

  Future<void> _checkConsents() async {
    try {
      (await _userApi.requiredConsentsCompleted()) ? _ready() : _set(SessionStatus.needsConsent);
    } on ApiException {
      // 세션이 만료돼 토큰이 지워졌으면 로그아웃. 그 밖(오프라인 등)에는 앱을 열어 두고, 동의가 없으면 서버가 403으로 다시 알린다
      (await _store.read() == null) ? _set(SessionStatus.signedOut) : _ready();
    }
  }

  void _ready() {
    _set(SessionStatus.ready);
    unawaited(_timezoneSync.run());
    if (onReady != null) unawaited(onReady!());
  }

  void _set(SessionStatus status) {
    if (_status == status) return;
    _status = status;
    notifyListeners();
  }
}
