import 'package:flutter/foundation.dart';

/// 지금 앱이 보여 주는 약관 버전. 약관이 확정되면 그 날짜로 바꾼다.
/// 서버의 `glucomate.consent.required-versions`보다 이르면 동의를 저장할 수 없다 (앱을 먼저 배포)
const consentVersion = '2026-12-18';

/// 동의 항목. 순서는 화면 순서, [code]는 서버 `ConsentType`
enum ConsentType {
  age14OrOlder('AGE_14_OR_OLDER', required: true, title: '만 14세 이상이에요', caption: '만 14세 미만은 가입할 수 없어요'),
  terms('TERMS', required: true, title: '서비스 이용약관', caption: '앱 이용 규칙'),
  privacy('PRIVACY', required: true, title: '개인정보 수집 · 이용', caption: '계정, 기기 정보'),
  sensitiveHealth('SENSITIVE_HEALTH', required: true, title: '건강정보 처리', caption: '혈당, 식사, 운동, 복약 기록'),
  marketing('MARKETING', required: false, title: '소식 알림 받기', caption: '새 기능 소식 (기록 알림과 별개)');

  const ConsentType(this.code, {required this.required, required this.title, required this.caption});

  final String code;
  final bool required;
  final String title;
  final String caption;
}

/// 동의 화면의 체크 상태
@immutable
class ConsentForm {
  const ConsentForm([this._checked = const {}, this.types = ConsentType.values]);

  /// 약관이 바뀌어 다시 받을 때: 남은 항목만
  const ConsentForm.of(List<ConsentType> types) : this(const {}, types);

  /// 이 화면에서 묻는 항목
  final List<ConsentType> types;
  final Set<ConsentType> _checked;

  bool isChecked(ConsentType type) => _checked.contains(type);

  bool get allChecked => types.every(isChecked);

  /// 필수 항목을 모두 체크해야 계속할 수 있다
  bool get canSubmit => types.where((t) => t.required).every(isChecked);

  ConsentForm toggle(ConsentType type) =>
      ConsentForm(isChecked(type) ? ({..._checked}..remove(type)) : {..._checked, type}, types);

  ConsentForm toggleAll() => ConsentForm(allChecked ? const {} : types.toSet(), types);

  /// `POST /users/me/consents` 본문. 체크한 항목만 담는다 (동의한 적 없는 선택 항목에 철회 기록을 남기지 않게)
  Map<String, Object> toRequest() => {
    'consents': [
      for (final type in types)
        if (isChecked(type)) {'type': type.code, 'version': consentVersion, 'agreed': true},
    ],
  };
}
