import 'package:flutter_test/flutter_test.dart';
import 'package:glucomate/core/api/api_exception.dart';
import 'package:glucomate/features/consent/consent_form.dart';
import 'package:glucomate/features/consent/consent_manage_screen.dart';
import 'package:glucomate/features/consent/consent_screen.dart';
import 'package:material_ui/material_ui.dart';
import 'package:mocktail/mocktail.dart';

import '../../support/screen_harness.dart';
import 'consent_fixture.dart';

void main() {
  late MockUserApi api;

  setUpAll(() {
    registerFallbackValue(ConsentType.terms);
    registerFallbackValue(const ConsentForm());
  });

  setUp(() {
    api = MockUserApi();
    when(() => api.consents()).thenAnswer((_) async => consentStatus());
    when(() => api.changeConsent(any(), agreed: any(named: 'agreed'))).thenAnswer((_) async => consentStatus());
  });

  group('동의 화면', () {
    testWidgets('약관이 바뀌었으면 바뀐 항목만 보이고 그 항목만 보낸다', (tester) async {
      when(() => api.consents()).thenAnswer((_) async => consentStatus(pending: ['TERMS']));
      when(() => api.saveConsents(any())).thenThrow(const NetworkException());
      await pumpScreen(tester, const ConsentScreen(), userApi: api);

      expect(find.textContaining('약관이 바뀌었어요'), findsOneWidget);
      expect(find.byKey(const Key('consent-terms')), findsOneWidget);
      expect(find.byKey(const Key('consent-privacy')), findsNothing);
      await tester.tap(find.byKey(const Key('consent-terms')));
      await tester.pumpAndSettle();
      await tester.tap(find.byKey(const Key('consent-submit')));
      await tester.pumpAndSettle();

      final sent = verify(() => api.saveConsents(captureAny())).captured.single as ConsentForm;
      expect(sent.toRequest(), {
        'consents': [
          {'type': 'TERMS', 'version': consentVersion, 'agreed': true},
        ],
      });
    });

    testWidgets('다시 동의하지 않으려면 로그아웃하거나 탈퇴할 수 있다', (tester) async {
      when(() => api.consents()).thenAnswer((_) async => consentStatus(pending: ['TERMS']));
      await pumpScreen(tester, const ConsentScreen(), userApi: api);

      expect(find.byKey(const Key('consent-sign-out')), findsOneWidget);
      expect(find.byKey(const Key('consent-withdraw')), findsOneWidget);
    });

    testWidgets('현황을 못 불러오면 다시 불러올 수 있다', (tester) async {
      when(() => api.consents()).thenThrow(const NetworkException());
      await pumpScreen(tester, const ConsentScreen(), userApi: api);

      when(() => api.consents()).thenAnswer((_) async => consentStatus(pending: ['TERMS'], none: true));
      await tester.tap(find.text('다시 불러오기'));
      await tester.pumpAndSettle();

      expect(find.byKey(const Key('consent-all')), findsOneWidget);
    });
  });

  group('동의 관리', () {
    testWidgets('철회할 수 없는 항목은 동의한 날만, 건강정보 · 소식은 켜고 끌 수 있다', (tester) async {
      await pumpScreen(tester, const ConsentManageScreen(), userApi: api);

      expect(find.byType(Switch), findsNWidgets(2));
      expect(find.text('2026.12.18 동의'), findsNWidgets(4));
    });

    testWidgets('건강정보 철회는 무엇이 멈추는지 알리고 확인을 받은 뒤 보낸다', (tester) async {
      await pumpScreen(tester, const ConsentManageScreen(), userApi: api);

      await tester.tap(find.byKey(const Key('manage-sensitiveHealth')));
      await tester.pumpAndSettle();
      expect(find.textContaining('새로 적거나 고칠 수 없'), findsOneWidget);
      await tester.tap(find.text('그대로 두기'));
      await tester.pumpAndSettle();
      verifyNever(() => api.changeConsent(any(), agreed: any(named: 'agreed')));

      await tester.tap(find.byKey(const Key('manage-sensitiveHealth')));
      await tester.pumpAndSettle();
      await tester.tap(find.byKey(const Key('revoke-confirm')));
      await tester.pumpAndSettle();
      verify(() => api.changeConsent(ConsentType.sensitiveHealth, agreed: false)).called(1);
    });

    testWidgets('소식 알림은 확인 없이 바로 바꾼다', (tester) async {
      await pumpScreen(tester, const ConsentManageScreen(), userApi: api);

      await tester.tap(find.byKey(const Key('manage-marketing')));
      await tester.pumpAndSettle();

      verify(() => api.changeConsent(ConsentType.marketing, agreed: true)).called(1);
    });

    testWidgets('철회한 건강정보는 다시 동의할 수 있다', (tester) async {
      when(() => api.consents()).thenAnswer((_) async => consentStatus(agreed: {'SENSITIVE_HEALTH': false}));
      await pumpScreen(tester, const ConsentManageScreen(), userApi: api);

      expect(find.text('2026.12.20 철회'), findsOneWidget);
      await tester.tap(find.byKey(const Key('manage-sensitiveHealth')));
      await tester.pumpAndSettle();

      verify(() => api.changeConsent(ConsentType.sensitiveHealth, agreed: true)).called(1);
    });
  });
}
