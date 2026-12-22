import 'dart:async';

import 'package:flutter/foundation.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import 'notification_api.dart';

/// 푸시 토큰 · 알림 탭 공급자. Firebase 설정 파일(google-services.json · GoogleService-Info.plist)이 생기면 FCM 구현으로 바꾼다
abstract class PushSource {
  /// 이 기기의 푸시 토큰 (권한이 없거나 설정 전이면 null)
  Future<String?> token();

  /// 사용자가 누른 알림의 데이터 (type · mealType · notificationId 등)
  Stream<Map<String, String>> get opened;
}

/// Firebase 설정 전: 토큰이 없어 등록하지 않는다
class NoPushSource implements PushSource {
  const NoPushSource();

  @override
  Future<String?> token() async => null;

  @override
  Stream<Map<String, String>> get opened => const Stream.empty();
}

final pushSourceProvider = Provider<PushSource>((ref) => const NoPushSource());

/// 로그인하면 기기 토큰을 등록하고, 로그아웃 전에 지운다. 실패해도 로그인 · 로그아웃을 막지 않는다
class DeviceRegistration {
  DeviceRegistration({required this.api, required this.source, required this.platform});

  final NotificationApi api;
  final PushSource source;

  /// ANDROID · IOS
  final String platform;

  String? _registered;

  Future<void> register() async {
    try {
      final token = await source.token();
      if (token == null) return;
      await api.registerToken(platform, token);
      _registered = token;
    } catch (_) {
      // 다음 로그인 · 앱 시작 때 다시 등록한다
    }
  }

  Future<void> unregister() async {
    try {
      final token = _registered ?? await source.token();
      if (token == null) return;
      await api.deleteToken(token);
    } catch (_) {
      // 서버가 모르는 토큰은 FCM 응답으로 정리된다
    } finally {
      _registered = null;
    }
  }
}

final deviceRegistrationProvider = Provider<DeviceRegistration>(
  (ref) => DeviceRegistration(
    api: ref.watch(notificationApiProvider),
    source: ref.watch(pushSourceProvider),
    platform: defaultTargetPlatform == TargetPlatform.iOS ? 'IOS' : 'ANDROID',
  ),
);
