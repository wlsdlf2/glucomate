import 'package:flutter/foundation.dart';
import 'package:material_ui/material_ui.dart';
import 'package:flutter/services.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import 'app.dart';

void main() {
  _registerFontLicenses();
  runApp(const ProviderScope(child: GlucomateApp()));
}

/// 앱에 넣은 글꼴의 OFL 라이선스를 '오픈소스 라이선스' 화면에 표시
void _registerFontLicenses() {
  LicenseRegistry.addLicense(() async* {
    yield LicenseEntryWithLineBreaks(['Do Hyeon'], await rootBundle.loadString('assets/fonts/OFL-DoHyeon.txt'));
    yield LicenseEntryWithLineBreaks(['Noto Sans KR'], await rootBundle.loadString('assets/fonts/OFL-NotoSansCJK.txt'));
  });
}
