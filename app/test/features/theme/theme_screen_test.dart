import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:glucomate/core/api/api_exception.dart';
import 'package:glucomate/core/theme/gm_colors.dart';
import 'package:glucomate/features/theme/theme_controller.dart';
import 'package:glucomate/features/theme/theme_screen.dart';
import 'package:material_ui/material_ui.dart';
import 'package:mocktail/mocktail.dart';

import '../../support/screen_harness.dart';

void main() {
  late MockUserApi api;

  setUp(() => api = MockUserApi());

  testWidgets('다섯 테마를 미리 보여 주고 무료라고 안내한다', (tester) async {
    await pumpScreen(tester, const ThemeScreen(), userApi: api);

    for (final theme in GmThemeId.values) {
      expect(find.byKey(Key('theme-${theme.name}')), findsOneWidget);
      expect(find.text(theme.label), findsOneWidget);
    }
    expect(find.text('모두 무료예요. 마이에서 언제든 바꿀 수 있어요.'), findsOneWidget);
  });

  testWidgets('지금 테마를 고른 채면 저장 버튼이 꺼져 있다', (tester) async {
    await pumpScreen(tester, const ThemeScreen(), userApi: api);

    final button = tester.widget<FilledButton>(find.widgetWithText(FilledButton, '이 색으로 저장'));
    expect(button.onPressed, isNull);
  });

  testWidgets('다른 테마를 고르고 저장하면 서버에 저장하고 앱 테마가 바뀌고 화면이 닫힌다', (tester) async {
    when(() => api.updateTheme(any())).thenAnswer((_) async {});
    await pumpScreen(tester, const ThemeScreen(), userApi: api, pushed: true);

    await tester.tap(find.byKey(const Key('theme-peach')));
    await tester.pumpAndSettle();
    await tester.tap(find.text('이 색으로 저장'));
    await tester.pumpAndSettle();

    verify(() => api.updateTheme('PEACH')).called(1);
    final container = ProviderScope.containerOf(tester.element(find.byKey(const Key('open'))));
    expect(container.read(themeProvider), GmThemeId.peach);
    expect(find.byType(ThemeScreen), findsNothing);
    expect(find.text('화면 테마를 바꿨어요'), findsOneWidget);
  });

  testWidgets('저장이 실패하면 화면에 남고 안내한다', (tester) async {
    when(() => api.updateTheme(any())).thenThrow(const NetworkException());
    await pumpScreen(tester, const ThemeScreen(), userApi: api, pushed: true);

    await tester.tap(find.byKey(const Key('theme-mint')));
    await tester.pumpAndSettle();
    await tester.tap(find.text('이 색으로 저장'));
    await tester.pumpAndSettle();

    expect(find.byType(ThemeScreen), findsOneWidget);
    expect(find.text(const NetworkException().message), findsOneWidget);
  });
}
