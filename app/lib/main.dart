import 'package:flutter/foundation.dart';
import 'package:material_ui/material_ui.dart';
import 'package:flutter/services.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import 'app.dart';
import 'core/config/app_config.dart';
import 'features/auth/social_sign_in.dart';
import 'features/notification/fcm_push_source.dart';
import 'features/notification/push.dart';

Future<void> main() async {
  WidgetsFlutterBinding.ensureInitialized();
  AppConfig.check();
  _registerFontLicenses();
  await initSocialSdks();
  final push = await createPushSource(initFirebaseMessaging);
  runApp(ProviderScope(overrides: [pushSourceProvider.overrideWithValue(push)], child: const GlucomateApp()));
}

/// 앱에 넣은 글꼴의 OFL 라이선스를 '오픈소스 라이선스' 화면에 표시
void _registerFontLicenses() {
  LicenseRegistry.addLicense(() async* {
    yield LicenseEntryWithLineBreaks(['Do Hyeon'], await rootBundle.loadString('assets/fonts/OFL-DoHyeon.txt'));
    yield LicenseEntryWithLineBreaks(['Noto Sans KR'], await rootBundle.loadString('assets/fonts/OFL-NotoSansCJK.txt'));
  });
}
