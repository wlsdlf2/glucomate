import 'dart:async';

import 'package:flutter/foundation.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import 'notification_api.dart';

/// 푸시 토큰 · 알림 탭 공급자. 실제 구현은 fcm_push_source.dart
abstract class PushSource {
  /// 알림 권한을 묻는다 (이미 답했으면 다시 묻지 않는 것은 OS가 정함)
  Future<void> requestPermission();

  /// 이번 실행에서는 [token]을 구하면서 권한을 묻지 않는다
  void postponePermission();

  /// 이 기기의 푸시 토큰 (권한이 없거나 설정 전이면 null)
  Future<String?> token();

  /// 권한을 묻지 않고 구하는 토큰 (로그아웃할 때 지우기용)
  Future<String?> existingToken();

  /// 토큰이 새로 발급될 때
  Stream<String> get tokenChanges;

  /// 사용자가 누른 알림의 데이터 (type · mealType · notificationId 등)
  Stream<Map<String, String>> get opened;
}

/// Firebase를 켤 수 없을 때: 토큰이 없어 등록하지 않는다
class NoPushSource implements PushSource {
  const NoPushSource();

  @override
  Future<void> requestPermission() async {}

  @override
  void postponePermission() {}

  @override
  Future<String?> token() async => null;

  @override
  Future<String?> existingToken() async => null;

  @override
  Stream<String> get tokenChanges => const Stream.empty();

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
  StreamSubscription<String>? _changes;

  Future<void> register() async {
    try {
      final token = await source.token();
      if (token == null) return;
      _changes ??= source.tokenChanges.listen(_register);
      await _register(token);
    } catch (_) {
      // 다음 로그인 · 앱 시작 때 다시 등록한다
    }
  }

  Future<void> _register(String token) async {
    try {
      await api.registerToken(platform, token);
      _registered = token;
    } catch (_) {
      // 다음 로그인 · 앱 시작 때 다시 등록한다
    }
  }

  Future<void> unregister() async {
    unawaited(_changes?.cancel());
    _changes = null;
    try {
      final token = _registered ?? await source.existingToken();
      if (token == null) return;
      await api.deleteToken(token);
    } catch (_) {
      // 서버가 모르는 토큰은 FCM 응답으로 정리된다
    } finally {
      _registered = null;
    }
  }
}

/// 로그인 확인 전에 누른 알림은 들고 있다가 준비되면 연다 (먼저 열면 로딩 화면으로 되돌려져 목적지를 잃는다)
class PushTapGate {
  PushTapGate({required this.open});

  final void Function(Map<String, String> data) open;

  bool _ready = false;
  bool _signedOut = false;
  Map<String, String>? _pending;

  void tapped(Map<String, String> data) {
    if (_ready) {
      open(data);
    } else if (!_signedOut) {
      _pending = data;
    }
  }

  /// 로그아웃 · 세션 만료: 다음에 로그인하는 사람이 같다는 보장이 없어 버린다
  void signedOut() {
    _ready = false;
    _signedOut = true;
    _pending = null;
  }

  void ready(bool value) {
    _ready = value;
    if (value) _signedOut = false;
    final pending = _pending;
    if (value && pending != null) {
      _pending = null;
      open(pending);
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
