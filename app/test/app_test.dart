import 'package:material_ui/material_ui.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:glucomate/app.dart';

void main() {
  Future<void> pumpApp(WidgetTester tester) async {
    await tester.pumpWidget(const ProviderScope(child: GlucomateApp()));
    await tester.pumpAndSettle();
  }

  testWidgets('하단 메뉴는 오늘 · 기록 · 인사이트 · 마이이고 처음에는 오늘이 열린다', (tester) async {
    await pumpApp(tester);

    final nav = find.byKey(const Key('bottom-nav'));
    for (final label in ['오늘', '기록', '인사이트', '마이']) {
      expect(find.descendant(of: nav, matching: find.text(label)), findsOneWidget);
    }
    expect(find.byKey(const Key('screen-today')), findsOneWidget);
  });

  testWidgets('하단 메뉴를 누르면 그 화면으로 바뀐다', (tester) async {
    await pumpApp(tester);
    final nav = find.byKey(const Key('bottom-nav'));

    await tester.tap(find.descendant(of: nav, matching: find.text('기록')));
    await tester.pumpAndSettle();
    expect(find.byKey(const Key('screen-records')), findsOneWidget);

    await tester.tap(find.descendant(of: nav, matching: find.text('마이')));
    await tester.pumpAndSettle();
    expect(find.byKey(const Key('screen-my')), findsOneWidget);
  });
}
