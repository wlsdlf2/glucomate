import 'package:flutter_test/flutter_test.dart';
import 'package:glucomate/features/auth/social_sign_in.dart';

class _FakeKakao implements KakaoGateway {
  _FakeKakao({this.talk = true, this.talkError, this.accountError});

  final bool talk;
  final Object? talkError;
  final Object? accountError;
  final calls = <String>[];

  @override
  Future<bool> isTalkInstalled() async => talk;

  @override
  Future<String> loginWithTalk() async {
    calls.add('talk');
    if (talkError != null) throw talkError!;
    return 'talk-token';
  }

  @override
  Future<String> loginWithAccount() async {
    calls.add('account');
    if (accountError != null) throw accountError!;
    return 'account-token';
  }

  @override
  Future<void> logout() async => calls.add('logout');
}

class _FakeGoogle implements GoogleGateway {
  _FakeGoogle({this.error, this.logoutError});

  final Object? error;
  final Object? logoutError;
  var loggedOut = false;

  @override
  Future<String> idToken() async {
    if (error != null) throw error!;
    return 'google-id-token';
  }

  @override
  Future<void> logout() async {
    if (logoutError != null) throw logoutError!;
    loggedOut = true;
  }
}

void main() {
  SdkSocialSignIn signIn({_FakeKakao? kakao, _FakeGoogle? google}) =>
      SdkSocialSignIn(kakao: kakao ?? _FakeKakao(), google: google ?? _FakeGoogle());

  test('카카오톡이 있으면 카카오톡으로 로그인한다', () async {
    final kakao = _FakeKakao();

    expect(await signIn(kakao: kakao).token(SocialProvider.kakao), 'talk-token');
    expect(kakao.calls, ['talk']);
  });

  test('카카오톡이 없으면 카카오계정으로 로그인한다', () async {
    expect(await signIn(kakao: _FakeKakao(talk: false)).token(SocialProvider.kakao), 'account-token');
  });

  test('카카오톡 로그인이 실패하면(톡에 로그인 안 됨 등) 카카오계정으로 이어 간다', () async {
    final kakao = _FakeKakao(talkError: Exception('not supported'));

    expect(await signIn(kakao: kakao).token(SocialProvider.kakao), 'account-token');
    expect(kakao.calls, ['talk', 'account']);
  });

  test('카카오톡에서 취소하면 토큰이 없고, 다른 로그인 창을 띄우지 않는다', () async {
    final kakao = _FakeKakao(talkError: const SignInCancelled());

    expect(await signIn(kakao: kakao).token(SocialProvider.kakao), isNull);
    expect(kakao.calls, ['talk']);
  });

  test('취소하면 토큰이 없다', () async {
    final kakao = _FakeKakao(talk: false, accountError: const SignInCancelled());
    final google = _FakeGoogle(error: const SignInCancelled());

    expect(await signIn(kakao: kakao).token(SocialProvider.kakao), isNull);
    expect(await signIn(google: google).token(SocialProvider.google), isNull);
  });

  test('Google은 ID 토큰을 준다', () async {
    expect(await signIn().token(SocialProvider.google), 'google-id-token');
  });

  test('취소가 아닌 실패는 그대로 던진다 (화면이 안내)', () async {
    final google = _FakeGoogle(error: Exception('config'));

    await expectLater(signIn(google: google).token(SocialProvider.google), throwsException);
  });

  test('로그아웃하면 두 SDK의 로그인도 지운다 (하나가 실패해도 계속)', () async {
    final kakao = _FakeKakao();
    final google = _FakeGoogle(logoutError: Exception('not signed in'));

    await signIn(kakao: kakao, google: google).signOut();

    expect(kakao.calls, ['logout']);
  });
}
