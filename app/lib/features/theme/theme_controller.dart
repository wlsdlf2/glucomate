import 'dart:async';

import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../core/api/api_exception.dart';
import '../../core/theme/gm_colors.dart';
import '../auth/auth_providers.dart';
import '../auth/session.dart';

/// 서버의 테마 이름 (SKY · PEACH · LAVENDER · MINT · LEMON)
extension GmThemeIdServer on GmThemeId {
  String get serverName => name.toUpperCase();

  /// 모르는 값(새 서버의 새 테마 등)이면 하늘
  static GmThemeId fromServer(String? value) =>
      GmThemeId.values.firstWhere((theme) => theme.serverName == value, orElse: () => GmThemeId.defaultTheme);
}

/// 지금 화면 테마 (F-10). 로그인하면 프로필에서 불러오고, 로그아웃하면 하늘
class ThemeController extends Notifier<GmThemeId> {
  /// 로그아웃할 때마다 올린다. 요청을 보낸 뒤 바뀌었으면 늦게 온 응답을 버린다 (이전 사용자의 테마가 남지 않게)
  int _generation = 0;

  @override
  GmThemeId build() => GmThemeId.defaultTheme;

  /// 실패하면(오프라인 등) 지금 테마를 그대로 둔다
  Future<void> load() async {
    final generation = _generation;
    try {
      final theme = GmThemeIdServer.fromServer(await ref.read(userApiProvider).theme());
      if (generation == _generation) state = theme;
    } on ApiException {
      // 다음 앱 시작 때 다시 불러온다
    }
  }

  /// 서버에 저장한 뒤 바꾼다. 실패하면 그대로 두고 예외를 던진다
  Future<void> choose(GmThemeId theme) async {
    final generation = _generation;
    await ref.read(userApiProvider).updateTheme(theme.serverName);
    if (generation == _generation) state = theme;
  }

  void reset() {
    _generation++;
    state = GmThemeId.defaultTheme;
  }
}

final themeProvider = NotifierProvider<ThemeController, GmThemeId>(ThemeController.new);

/// 세션이 준비되면 테마를 불러오고, 로그아웃하면 하늘로 (앱에서 watch)
final themeLoaderProvider = Provider<void>((ref) {
  final session = ref.watch(sessionProvider);
  final controller = ref.read(themeProvider.notifier);
  var last = session.status;
  void onChange() {
    final status = session.status;
    if (status == last) return;
    last = status;
    if (status == SessionStatus.ready) unawaited(controller.load());
    if (status == SessionStatus.signedOut) controller.reset();
  }

  if (session.status == SessionStatus.ready) unawaited(controller.load());
  session.addListener(onChange);
  ref.onDispose(() => session.removeListener(onChange));
});
