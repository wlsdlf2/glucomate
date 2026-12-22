import 'package:flutter_test/flutter_test.dart';
import 'package:glucomate/features/consent/consent_form.dart';
import 'package:glucomate/features/consent/consent_status.dart';

import 'consent_fixture.dart';

void main() {
  test('서버 현황을 읽는다: 항목별 동의 여부, 다시 동의할 항목', () {
    final status = consentStatus(pending: ['TERMS'], agreed: {'SENSITIVE_HEALTH': false});

    expect(status.requiredCompleted, isFalse);
    expect(status.pending, [ConsentType.terms]);
    expect(status.of(ConsentType.privacy)?.agreed, isTrue);
    expect(status.of(ConsentType.sensitiveHealth)?.agreed, isFalse);
    expect(status.of(ConsentType.marketing), isNull);
  });

  test('처음이면 모든 항목을, 약관이 바뀌어 다시 받을 때는 남은 필수 항목만 묻는다', () {
    expect(consentStatus(pending: ['TERMS'], none: true).toAsk, ConsentType.values);
    expect(consentStatus(pending: ['TERMS', 'PRIVACY']).toAsk, [ConsentType.terms, ConsentType.privacy]);
  });

  test('이 앱이 모르는 항목은 건너뛴다', () {
    final status = ConsentStatus.fromJson({
      'requiredCompleted': true,
      'pending': ['NEW_TYPE'],
      'consents': [
        {'type': 'NEW_TYPE', 'version': '2027-01-01', 'agreed': true, 'agreedAt': '2027-01-01T00:00:00Z'},
      ],
    });

    expect(status.pending, isEmpty);
    expect(status.isFirst, isFalse);
  });
}
