import 'package:flutter_test/flutter_test.dart';
import 'package:glucomate/core/config/app_config.dart';
import 'package:glucomate/features/consent/consent_manage_screen.dart';
import 'package:glucomate/features/consent/consent_screen.dart';
import 'package:glucomate/features/consent/legal_links.dart';
import 'package:material_ui/material_ui.dart';
import 'package:mocktail/mocktail.dart';

import '../../support/screen_harness.dart';
import 'consent_fixture.dart';

void main() {
  late MockUserApi api;
  late List<Uri> opened;

  setUp(() {
    api = MockUserApi();
    opened = [];
    when(() => api.consents()).thenAnswer((_) async => consentStatus(pending: ['TERMS'], none: true));
  });

  Future<void> pump(WidgetTester tester, Widget screen, {String terms = '', String privacy = ''}) => pumpScreen(
    tester,
    screen,
    userApi: api,
    overrides: [
      legalUrlsProvider.overrideWithValue((terms: terms, privacy: privacy)),
      openUrlProvider.overrideWithValue((url) async {
        opened.add(url);
        return true;
      }),
    ],
  );

  for (final (name, screen) in [('동의 화면', const ConsentScreen()), ('동의 관리', const ConsentManageScreen())]) {
    testWidgets('$name: 게시 주소가 있으면 전문을 열 수 있다', (tester) async {
      await pump(tester, screen, terms: 'https://example.com/terms', privacy: 'https://example.com/privacy');

      for (final key in ['legal-terms', 'legal-privacy']) {
        await tester.scrollUntilVisible(find.byKey(Key(key)), 100, scrollable: find.byType(Scrollable).first);
        await tester.tap(find.byKey(Key(key)));
      }

      expect(opened, [Uri.parse('https://example.com/terms'), Uri.parse('https://example.com/privacy')]);
    });

    testWidgets('$name: 주소가 없으면 링크를 보이지 않는다', (tester) async {
      await pump(tester, screen);

      expect(find.byKey(const Key('legal-terms')), findsNothing);
      expect(find.byKey(const Key('legal-privacy')), findsNothing);
    });
  }

  testWidgets('전문을 열지 못하면 안내한다', (tester) async {
    await pumpScreen(
      tester,
      const ConsentScreen(),
      userApi: api,
      overrides: [
        legalUrlsProvider.overrideWithValue((terms: 'https://example.com/terms', privacy: '')),
        openUrlProvider.overrideWithValue((url) async => false),
      ],
    );
    await tester.scrollUntilVisible(
      find.byKey(const Key('legal-terms')),
      100,
      scrollable: find.byType(Scrollable).first,
    );
    await tester.tap(find.byKey(const Key('legal-terms')));
    await tester.pump();

    expect(find.text('문서를 열지 못했어요. 잠시 뒤 다시 시도해 주세요.'), findsOneWidget);
  });

  test('전문 주소는 https만 받는다', () {
    expect(AppConfig.resolveLegalUrl('TERMS_URL', ''), '');
    expect(AppConfig.resolveLegalUrl('TERMS_URL', 'https://example.com/t'), 'https://example.com/t');
    expect(() => AppConfig.resolveLegalUrl('TERMS_URL', 'http://example.com/t'), throwsStateError);
    expect(() => AppConfig.resolveLegalUrl('TERMS_URL', 'https:'), throwsStateError);
    expect(() => AppConfig.resolveLegalUrl('TERMS_URL', 'https:///t'), throwsStateError);
  });
}
