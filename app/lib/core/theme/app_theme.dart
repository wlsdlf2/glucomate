import 'package:material_ui/material_ui.dart';

import 'gm_colors.dart';
import 'gm_tokens.dart';

/// 디자인 토큰으로 만든 앱 테마. 화면은 [GmColors]와 [GmText]를 직접 쓰고,
/// Material 기본 위젯(스낵바, 다이얼로그 등)은 아래 매핑을 따른다.
ThemeData buildAppTheme(GmThemeId id) {
  final c = GmColors.of(id);
  final scheme = ColorScheme.light(
    primary: c.primary,
    onPrimary: c.onPrimary,
    secondary: c.ink,
    onSecondary: c.onInk,
    surface: c.surface,
    onSurface: c.ink,
    onSurfaceVariant: c.inkSoft,
    outline: c.line,
    outlineVariant: c.line,
    error: c.ink, // 경고 신호등 색을 쓰지 않는다 (design-system.md 원칙 1)
    onError: c.onInk,
  );

  return ThemeData(
    useMaterial3: true,
    colorScheme: scheme,
    scaffoldBackgroundColor: c.bg,
    fontFamily: GmText.sans,
    appBarTheme: AppBarThemeData(
      backgroundColor: c.bg,
      foregroundColor: c.ink,
      scrolledUnderElevation: 0,
      titleTextStyle: GmText.title.copyWith(color: c.ink),
    ),
    textTheme: TextTheme(
      displayLarge: GmText.numberXl,
      headlineMedium: GmText.titleXl,
      titleLarge: GmText.title,
      titleMedium: GmText.cardTitle,
      bodyLarge: GmText.body,
      bodyMedium: GmText.body,
      bodySmall: GmText.bodySm,
      labelLarge: GmText.button,
      labelSmall: GmText.label,
    ).apply(bodyColor: c.ink, displayColor: c.ink),
    dividerTheme: DividerThemeData(color: c.line, thickness: 1, space: 1),
    snackBarTheme: SnackBarThemeData(
      backgroundColor: c.ink,
      contentTextStyle: GmText.body.copyWith(color: c.onInk),
      behavior: SnackBarBehavior.floating,
      shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(GmRadius.md)),
    ),
    extensions: [c],
  );
}
