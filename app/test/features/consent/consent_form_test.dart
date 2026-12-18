import 'package:flutter_test/flutter_test.dart';
import 'package:glucomate/features/consent/consent_form.dart';

void main() {
  const required = [
    ConsentType.age14OrOlder,
    ConsentType.terms,
    ConsentType.privacy,
    ConsentType.sensitiveHealth,
  ];

  ConsentForm checkAll(ConsentForm form, Iterable<ConsentType> types) =>
      types.fold(form, (f, type) => f.toggle(type));

  test('항목은 필수 4개(만 14세 · 약관 · 개인정보 · 건강정보)와 선택 1개(소식 알림) 순서다', () {
    expect(ConsentType.values, [...required, ConsentType.marketing]);
    expect(ConsentType.values.where((t) => t.required), required);
  });

  test('처음에는 아무것도 체크되지 않았고 계속할 수 없다', () {
    const form = ConsentForm();

    expect(ConsentType.values.where(form.isChecked), isEmpty);
    expect(form.canSubmit, isFalse);
    expect(form.allChecked, isFalse);
  });

  test('필수 4개를 모두 체크하면 선택 없이도 계속할 수 있다', () {
    final form = checkAll(const ConsentForm(), required);

    expect(form.canSubmit, isTrue);
    expect(form.allChecked, isFalse);
  });

  for (final missing in required) {
    test('필수 중 ${missing.name}이 빠지면 계속할 수 없다', () {
      final form = checkAll(
        const ConsentForm(),
        ConsentType.values.where((t) => t != missing),
      );

      expect(form.canSubmit, isFalse);
    });
  }

  test('모두 동의를 누르면 5개가 모두 체크되고, 다시 누르면 모두 풀린다', () {
    final all = const ConsentForm().toggleAll();
    expect(ConsentType.values.every(all.isChecked), isTrue);
    expect(all.allChecked, isTrue);

    final none = all.toggleAll();
    expect(ConsentType.values.where(none.isChecked), isEmpty);
  });

  test('일부만 체크된 상태에서 모두 동의를 누르면 모두 체크된다', () {
    final form = const ConsentForm().toggle(ConsentType.terms).toggleAll();

    expect(ConsentType.values.every(form.isChecked), isTrue);
  });

  test('모두 체크된 상태에서 하나를 풀면 모두 동의도 풀린다', () {
    final form = const ConsentForm().toggleAll().toggle(ConsentType.marketing);

    expect(form.allChecked, isFalse);
    expect(form.canSubmit, isTrue);
  });

  test('저장 요청에는 체크한 항목만 약관 버전과 함께 담는다 (동의한 적 없는 선택 항목에 철회 기록을 남기지 않게)', () {
    final form = checkAll(const ConsentForm(), required);

    expect(form.toRequest(), {
      'consents': [
        {'type': 'AGE_14_OR_OLDER', 'version': '2026-12-18', 'agreed': true},
        {'type': 'TERMS', 'version': '2026-12-18', 'agreed': true},
        {'type': 'PRIVACY', 'version': '2026-12-18', 'agreed': true},
        {'type': 'SENSITIVE_HEALTH', 'version': '2026-12-18', 'agreed': true},
      ],
    });
  });

  test('선택까지 체크하면 선택 항목도 담는다', () {
    final form = const ConsentForm().toggleAll();

    expect((form.toRequest()['consents'] as List).last, {
      'type': 'MARKETING',
      'version': '2026-12-18',
      'agreed': true,
    });
  });
}
