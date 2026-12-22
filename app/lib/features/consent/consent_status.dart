import 'package:flutter/foundation.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../auth/auth_providers.dart';
import 'consent_form.dart';

/// 항목 하나의 마지막 동의 · 철회
@immutable
class ConsentItem {
  const ConsentItem({required this.agreed, this.agreedAt, this.revokedAt});

  final bool agreed;
  final DateTime? agreedAt;
  final DateTime? revokedAt;
}

/// 동의 현황 (`GET /users/me/consents`)
@immutable
class ConsentStatus {
  const ConsentStatus._({required this.requiredCompleted, required this.pending, required this._items});

  /// 이 앱이 모르는 항목은 건너뛴다 (서버가 먼저 새 항목을 받을 수 있음)
  factory ConsentStatus.fromJson(Map<String, dynamic> json) => ConsentStatus._(
    requiredCompleted: json['requiredCompleted'] as bool,
    pending: [
      for (final type in ConsentType.values)
        if ((json['pending'] as List).contains(type.code)) type,
    ],
    items: {
      for (final item in (json['consents'] as List).cast<Map<String, dynamic>>())
        item['type'] as String: ConsentItem(
          agreed: item['agreed'] as bool,
          agreedAt: _time(item['agreedAt']),
          revokedAt: _time(item['revokedAt']),
        ),
    },
  );

  final bool requiredCompleted;

  /// (다시) 동의해야 하는 필수 항목
  final List<ConsentType> pending;

  final Map<String, ConsentItem> _items;

  /// 동의한 적이 없으면 null
  ConsentItem? of(ConsentType type) => _items[type.code];

  /// 아무 항목에도 동의한 적이 없음 (가입 중)
  bool get isFirst => _items.isEmpty;

  /// 동의 화면에서 물을 항목: 처음이면 모두, 약관이 바뀌었으면 남은 필수 항목만 (철회한 건강정보를 다시 묻지 않게)
  List<ConsentType> get toAsk => isFirst ? ConsentType.values : pending;

  static DateTime? _time(Object? value) => value == null ? null : DateTime.parse(value as String);
}

final consentStatusProvider = FutureProvider.autoDispose<ConsentStatus>(
  (ref) => ref.watch(userApiProvider).consents(),
  retry: (retryCount, error) => null,
);
