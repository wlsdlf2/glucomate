import 'dart:async';

import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_timezone/flutter_timezone.dart';

import '../../core/api/api_client.dart';
import '../../core/config/app_config.dart';
import '../notification/local_notifications.dart';
import '../notification/push.dart';
import '../outbox/outbox_providers.dart';
import '../user/timezone_sync.dart';
import '../user/user_api.dart';
import 'auth_api.dart';
import 'auth_signals.dart';
import 'session.dart';
import 'social_sign_in.dart';
import 'token_store.dart';

/// 개발용 로그인 버튼을 보일지 (테스트에서 바꿔 끼움)
final devLoginProvider = Provider<bool>((ref) => AppConfig.devLogin);

final tokenStoreProvider = Provider<TokenStore>((ref) => SecureTokenStore());

/// 인터셉터 → 세션 알림 (provider 순환 없이)
final authSignalsProvider = Provider<AuthSignals>((ref) {
  final signals = AuthSignals();
  ref.onDispose(signals.dispose);
  return signals;
});

final Provider<AuthApi> authApiProvider = Provider<AuthApi>(
  (ref) => AuthApi(plain: ref.watch(plainDioProvider), authed: ref.watch(dioProvider)),
);

final userApiProvider = Provider<UserApi>((ref) => UserApi(ref.watch(dioProvider)));

/// 로그인 · 동의 상태. 만들 때 바로 확인을 시작한다
final sessionProvider = Provider<Session>((ref) {
  final session = Session(
    store: ref.watch(tokenStoreProvider),
    authApi: ref.watch(authApiProvider),
    userApi: ref.watch(userApiProvider),
    timezoneSync: TimezoneSync(
      userApi: ref.watch(userApiProvider),
      deviceTimezone: () async => (await FlutterTimezone.getLocalTimezone()).identifier,
    ),
    onReady: () => ref.read(deviceRegistrationProvider).register(),
    beforeSignOut: () => ref.read(deviceRegistrationProvider).unregister(),
    afterSignOut: () async {
      final social = ref.read(socialSignInProvider);
      try {
        await ref.read(clearNotificationsProvider)();
      } finally {
        await social.signOut();
      }
    },
    afterWithdraw: () => ref.read(outboxSenderProvider).clear(),
  );
  final signals = ref
      .watch(authSignalsProvider)
      .stream
      .listen(
        (signal) => switch (signal) {
          AuthSignal.sessionExpired => session.expired(),
          AuthSignal.consentRequired => session.consentRequired(),
        },
      );
  unawaited(session.start());
  ref.onDispose(() {
    unawaited(signals.cancel());
    session.dispose();
  });
  return session;
});
