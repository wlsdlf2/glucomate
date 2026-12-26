import 'package:flutter_test/flutter_test.dart';
import 'package:glucomate/core/theme/app_theme.dart';
import 'package:glucomate/core/theme/gm_colors.dart';

void main() {
  test('모든 테마의 상단 바는 화면 배경과 같은 색이고, 스크롤해도 색이 바뀌지 않는다', () {
    for (final id in GmThemeId.values) {
      final theme = buildAppTheme(id);

      expect(theme.appBarTheme.backgroundColor, theme.scaffoldBackgroundColor);
      expect(theme.appBarTheme.scrolledUnderElevation, 0);
    }
  });
}
