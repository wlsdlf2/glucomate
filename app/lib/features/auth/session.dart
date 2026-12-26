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

  /// 필수 동의는 했지만 남은 온보딩(기본 정보 · 생활 시간 · 약 · 알림 · 테마) 전
  needsOnboarding,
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
    this.afterSignOut,
    this.afterWithdraw,
    this.beforeSignOutTimeout = const Duration(seconds: 3),
  });

  /// 기기 지우기가 오래 걸려도(오프라인 등) 로그아웃은 이만큼만 기다린다
  final Duration beforeSignOutTimeout;

  /// 준비 상태가 될 때마다 (기기 토큰 등록)
  final Future<void> Function()? onReady;

  /// 로그아웃할 때 토큰을 지우기 전에 (기기 토큰 지우기, 인증이 필요해서)
  final Future<void> Function()? beforeSignOut;

  /// 로그아웃 · 탈퇴한 뒤 (소셜 SDK에 남은 로그인 지우기)
  final Future<void> Function()? afterSignOut;

  /// 탈퇴한 뒤 기기에 남은 기록을 지운다
  final Future<void> Function()? afterWithdraw;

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
  Future<void> signIn(String socialToken, {String provider = 'kakao', String? nonce, String? authorizationCode}) async {
    await _store.save(
      await _authApi.login(socialToken, provider: provider, nonce: nonce, authorizationCode: authorizationCode),
    );
    await _checkConsents();
  }

  Future<void> submitConsents(ConsentForm form) async {
    (await _userApi.saveConsents(form)) ? await _checkOnboarding() : _set(SessionStatus.needsConsent);
  }

  /// 실패하면 [ApiException]을 그대로 던진다 (화면이 안내)
  Future<void> completeOnboarding() async {
    await _userApi.completeOnboarding();
    _ready();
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
    _clearSocialSignIn();
  }

  /// 탈퇴: 서버가 모두 지운 뒤 기기의 기록 · 토큰도 지운다. 실패하면 아무것도 지우지 않고 [ApiException]을 그대로 던진다
  Future<void> withdraw() async {
    await _userApi.withdraw();
    try {
      await afterWithdraw?.call();
    } catch (_) {
      // 못 지운 기록은 다음에 누가 로그인할 때 지워진다 (탈퇴한 사용자의 것이라 보내지 않음)
    }
    await _store.clear();
    _set(SessionStatus.signedOut);
    _clearSocialSignIn();
  }

  /// 화면은 먼저 옮기고 뒤에서 지운다
  void _clearSocialSignIn() {
    final clear = afterSignOut;
    if (clear != null) unawaited(Future.sync(clear).catchError((Object _) {}));
  }

  Future<void> _checkConsents() async {
    try {
      if (!await _userApi.requiredConsentsCompleted()) return _set(SessionStatus.needsConsent);
    } on ApiException {
      // 세션이 만료돼 토큰이 지워졌으면 로그아웃. 그 밖(오프라인 등)에는 앱을 열어 두고, 동의가 없으면 서버가 403으로 다시 알린다
      return (await _store.read() == null) ? _set(SessionStatus.signedOut) : _ready();
    }
    await _checkOnboarding();
  }

  Future<void> _checkOnboarding() async {
    try {
      if (await _userApi.onboardingCompleted()) return _ready();
    } on ApiException {
      // 오프라인 등: 앱을 열어 두고 다음 시작 때 다시 확인한다
      return (await _store.read() == null) ? _set(SessionStatus.signedOut) : _ready();
    }
    _set(SessionStatus.needsOnboarding);
    unawaited(_timezoneSync.run());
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
