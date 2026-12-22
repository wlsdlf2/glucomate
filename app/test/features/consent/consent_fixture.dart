import 'package:glucomate/features/consent/consent_status.dart';

/// `GET /users/me/consents`: 필수 4개에 동의한 상태에서 [agreed]로 바꾸거나 더한다. [none]이면 동의한 적 없음
ConsentStatus consentStatus({
  List<String> pending = const [],
  Map<String, bool> agreed = const {},
  bool none = false,
}) => ConsentStatus.fromJson({
  'requiredCompleted': pending.isEmpty,
  'pending': pending,
  'consents': [
    if (!none)
      for (final MapEntry(key: type, value: on) in {
        'AGE_14_OR_OLDER': true,
        'TERMS': true,
        'PRIVACY': true,
        'SENSITIVE_HEALTH': true,
        ...agreed,
      }.entries)
        {
          'type': type,
          'version': '2026-12-18',
          'agreed': on,
          'agreedAt': '2026-12-18T01:00:00Z',
          'revokedAt': on ? null : '2026-12-20T01:00:00Z',
        },
  ],
});
