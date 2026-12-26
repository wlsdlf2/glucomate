import 'package:flutter/foundation.dart';
import 'package:flutter/services.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:google_sign_in/google_sign_in.dart';
import 'package:kakao_flutter_sdk_user/kakao_flutter_sdk_user.dart';
import 'package:sign_in_with_apple/sign_in_with_apple.dart';

import '../../core/config/app_config.dart';
import 'login_nonce.dart';

/// 이름이 곧 서버 로그인 경로 (`/auth/{name}/login`)
enum SocialProvider { kakao, google, apple }

/// 사용자가 로그인 창을 닫았거나 동의를 취소함. 오류가 아니다
class SignInCancelled implements Exception {
  const SignInCancelled();
}

abstract interface class KakaoGateway {
  Future<bool> isTalkInstalled();

  /// 카카오 액세스 토큰. 취소하면 [SignInCancelled]
  Future<String> loginWithTalk();

  Future<String> loginWithAccount();

  Future<void> logout();
}

abstract interface class GoogleGateway {
  /// Google ID 토큰과 nonce. 취소하면 [SignInCancelled]
  Future<SocialCredential> credential();

  Future<void> logout();
}

/// 서버에 보낼 값. [authorizationCode]는 Apple만 (탈퇴할 때 서버가 폐기할 토큰을 받는 데 씀)
class SocialCredential {
  const SocialCredential(this.token, {this.authorizationCode, this.nonce});

  final String token;

  /// ID 토큰을 쓰는 Google · Apple만
  final String? nonce;
  final String? authorizationCode;
}

abstract interface class AppleGateway {
  /// Apple identity token, nonce, authorizationCode. 취소하면 [SignInCancelled]
  Future<SocialCredential> credential();
}

abstract interface class SocialSignIn {
  /// 취소하면 null, 그 밖의 실패는 던진다
  Future<SocialCredential?> credential(SocialProvider provider);

  /// SDK에 남은 로그인을 지운다 (다음에 계정을 다시 고를 수 있게). 실패해도 던지지 않는다
  Future<void> signOut();
}

class SdkSocialSignIn implements SocialSignIn {
  SdkSocialSignIn({required this._kakao, required this._google, required this._apple});

  final KakaoGateway _kakao;
  final GoogleGateway _google;
  final AppleGateway _apple;

  @override
  Future<SocialCredential?> credential(SocialProvider provider) async {
    try {
      return await switch (provider) {
        SocialProvider.kakao => _kakaoToken().then(SocialCredential.new),
        SocialProvider.google => _google.credential(),
        SocialProvider.apple => _apple.credential(),
      };
    } on SignInCancelled {
      return null;
    }
  }

  Future<String> _kakaoToken() async {
    if (!await _kakao.isTalkInstalled()) return _kakao.loginWithAccount();
    try {
      return await _kakao.loginWithTalk();
    } on SignInCancelled {
      rethrow;
    } catch (_) {
      // 카카오톡에 계정이 연결돼 있지 않은 경우 등
      return _kakao.loginWithAccount();
    }
  }

  @override
  Future<void> signOut() async {
    for (final logout in [_kakao.logout, _google.logout]) {
      try {
        await logout();
      } catch (_) {
        // 그 제공자로 로그인한 적이 없으면 실패한다
      }
    }
  }
}

class KakaoSdkGateway implements KakaoGateway {
  @override
  Future<bool> isTalkInstalled() => isKakaoTalkInstalled();

  @override
  Future<String> loginWithTalk() => _login(UserApi.instance.loginWithKakaoTalk);

  @override
  Future<String> loginWithAccount() => _login(UserApi.instance.loginWithKakaoAccount);

  @override
  Future<void> logout() async => UserApi.instance.logout();

  Future<String> _login(Future<OAuthToken> Function() login) async {
    try {
      return (await login()).accessToken;
    } on PlatformException catch (e) {
      if (e.code == 'CANCELED') throw const SignInCancelled();
      rethrow;
    } on KakaoClientException catch (e) {
      if (e.reason == ClientErrorCause.cancelled) throw const SignInCancelled();
      rethrow;
    } on KakaoAuthException catch (e) {
      if (e.error == AuthErrorCause.accessDenied) throw const SignInCancelled();
      rethrow;
    }
  }
}

class GoogleSdkGateway implements GoogleGateway {
  Future<void>? _initialized;

  /// 플러그인이 nonce를 initialize에서 한 번만 받으므로 앱을 켤 때마다 하나
  static final _nonce = LoginNonce.generate();

  /// initialize는 한 번만. 실패하면 다음에 다시 한다
  Future<void> _initialize() => _initialized ??= GoogleSignIn.instance
      .initialize(serverClientId: AppConfig.googleServerClientId, nonce: _nonce.hashed)
      .onError((Object e, StackTrace s) {
        _initialized = null;
        return Future<void>.error(e, s);
      });

  @override
  Future<SocialCredential> credential() async {
    await _initialize();
    try {
      final account = await GoogleSignIn.instance.authenticate();
      final token = account.authentication.idToken;
      if (token == null) throw StateError('Google ID 토큰이 없습니다');
      return SocialCredential(token, nonce: _nonce.raw);
    } on GoogleSignInException catch (e) {
      if (e.code == GoogleSignInExceptionCode.canceled) throw const SignInCancelled();
      rethrow;
    }
  }

  @override
  Future<void> logout() async {
    await _initialize();
    await GoogleSignIn.instance.signOut();
  }
}

/// Apple 로그인 (iOS). 이름 · 이메일은 요청하지 않는다. SDK에 남는 로그인이 없어 로그아웃은 없다
class AppleSdkGateway implements AppleGateway {
  @override
  Future<SocialCredential> credential() async {
    final nonce = LoginNonce.generate();
    try {
      final apple = await SignInWithApple.getAppleIDCredential(scopes: [], nonce: nonce.hashed);
      final token = apple.identityToken;
      if (token == null) throw StateError('Apple ID 토큰이 없습니다');
      return SocialCredential(token, authorizationCode: apple.authorizationCode, nonce: nonce.raw);
    } on SignInWithAppleAuthorizationException catch (e) {
      if (e.code == AuthorizationErrorCode.canceled) throw const SignInCancelled();
      rethrow;
    }
  }
}

/// 앱 시작 때 한 번. 실패해도 앱은 뜬다 (카카오 로그인을 누르면 안내)
Future<void> initSocialSdks() async {
  try {
    await KakaoSdk.init(nativeAppKey: AppConfig.kakaoNativeAppKey);
  } catch (e) {
    FlutterError.reportError(FlutterErrorDetails(exception: e, library: 'social sign in'));
  }
}

final socialSignInProvider = Provider<SocialSignIn>(
  (ref) => SdkSocialSignIn(kakao: KakaoSdkGateway(), google: GoogleSdkGateway(), apple: AppleSdkGateway()),
);
