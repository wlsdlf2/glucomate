import 'package:dio/dio.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../core/api/api_client.dart';
import '../../core/api/call_api.dart';
import 'notification.dart';

class NotificationApi {
  NotificationApi(this._dio);

  final Dio _dio;

  Future<NotificationSettings> settings() => callApi(() async {
    final response = await _dio.get<Map<String, dynamic>>('/notification-settings');
    return NotificationSettings.fromJson(response.data!);
  });

  Future<NotificationSettings> change(String type, bool enabled) => callApi(() async {
    final response = await _dio.patch<Map<String, dynamic>>(
      '/notification-settings',
      data: {
        'items': [
          {'type': type, 'enabled': enabled},
        ],
      },
    );
    return NotificationSettings.fromJson(response.data!);
  });

  /// 자동으로 줄어든 알림 빈도를 원래대로
  Future<NotificationSettings> resetFrequency() => callApi(() async {
    final response = await _dio.post<Map<String, dynamic>>('/notification-settings/reset-frequency');
    return NotificationSettings.fromJson(response.data!);
  });

  Future<void> registerToken(String platform, String token) =>
      callApi(() => _dio.post<void>('/device-tokens', data: {'platform': platform, 'token': token}));

  /// 토큰은 경로가 아니라 본문으로 (접근 로그에 남지 않게)
  Future<void> deleteToken(String token) => callApi(() => _dio.delete<void>('/device-tokens', data: {'token': token}));

  /// 알림 열람 · 버튼 응답 (OPENED 등). 자동 빈도 조절에 쓰인다
  Future<void> respond(String notificationId, String response) => callApi(
    () => _dio.post<void>(
      '/notifications/${Uri.encodeComponent(notificationId)}/responses',
      data: {'response': response},
    ),
  );
}

final notificationApiProvider = Provider<NotificationApi>((ref) => NotificationApi(ref.watch(dioProvider)));

final notificationSettingsProvider = FutureProvider.autoDispose<NotificationSettings>(
  (ref) => ref.watch(notificationApiProvider).settings(),
  retry: (retryCount, error) => null,
);
