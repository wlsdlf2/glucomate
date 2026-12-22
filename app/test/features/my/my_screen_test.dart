import 'package:flutter_test/flutter_test.dart';
import 'package:glucomate/features/my/my_screen.dart';
import 'package:material_ui/material_ui.dart';
import 'package:mocktail/mocktail.dart';

import '../../support/screen_harness.dart';
import '../consent/consent_fixture.dart';

void main() {
  testWidgets('꾸미기에 화면 테마(지금 테마 이름)와 말랑이의 방, 그리고 로그아웃', (tester) async {
    await pumpScreen(tester, const MyScreen());

    expect(find.text('꾸미기'), findsOneWidget);
    expect(find.byKey(const Key('my-theme')), findsOneWidget);
    expect(find.descendant(of: find.byKey(const Key('my-theme')), matching: find.text('하늘')), findsOneWidget);
    expect(find.byKey(const Key('my-room')), findsOneWidget);
    await tester.scrollUntilVisible(find.byKey(const Key('sign-out')), 200);
    expect(find.byKey(const Key('sign-out')), findsOneWidget);
  });

  testWidgets('내 데이터에 동의 관리와 건강정보 동의 상태', (tester) async {
    final api = MockUserApi();
    when(() => api.consents()).thenAnswer((_) async => consentStatus(agreed: {'SENSITIVE_HEALTH': false}));
    await pumpScreen(tester, const MyScreen(), userApi: api);

    await tester.scrollUntilVisible(find.byKey(const Key('my-consents')), 200);
    expect(find.text('건강정보 철회함'), findsOneWidget);
  });

  testWidgets('내 데이터에 탈퇴', (tester) async {
    await pumpScreen(tester, const MyScreen());

    await tester.scrollUntilVisible(find.byKey(const Key('my-withdraw')), 200);
    expect(find.text('기록 즉시 삭제'), findsOneWidget);
  });

  testWidgets('기록에 기본 정보 · 생활 시간 (온보딩에서 고른 것을 고친다)', (tester) async {
    await pumpScreen(tester, const MyScreen());

    expect(find.byKey(const Key('my-dashboard')), findsOneWidget);
    expect(find.byKey(const Key('my-profile')), findsOneWidget);
    expect(find.byKey(const Key('my-routine')), findsOneWidget);
  });
}
