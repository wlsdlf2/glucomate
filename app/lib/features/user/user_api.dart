import 'package:dio/dio.dart';

import '../../core/api/call_api.dart';
import '../consent/consent_form.dart';

class UserApi {
  UserApi(this._dio);

  final Dio _dio;

  /// 필수 동의를 마쳤는지 (`GET /users/me/consents`)
  Future<bool> requiredConsentsCompleted() => callApi(() async {
    final response = await _dio.get<Map<String, dynamic>>('/users/me/consents');
    return response.data!['requiredCompleted'] as bool;
  });

  /// 동의를 저장하고, 필수 동의를 마쳤는지 돌려준다
  Future<bool> saveConsents(ConsentForm form) => callApi(() async {
    final response = await _dio.post<Map<String, dynamic>>('/users/me/consents', data: form.toRequest());
    return response.data!['requiredCompleted'] as bool;
  });

  /// 프로필 타임존 (IANA ID)
  Future<String> timezone() => callApi(() async {
    final response = await _dio.get<Map<String, dynamic>>('/users/me');
    return (response.data!['profile'] as Map<String, dynamic>)['timezone'] as String;
  });

  /// 프로필 화면 테마 (서버 이름, 예: SKY)
  Future<String?> theme() => callApi(() async {
    final response = await _dio.get<Map<String, dynamic>>('/users/me');
    return (response.data!['profile'] as Map<String, dynamic>)['theme'] as String?;
  });

  Future<void> updateTheme(String theme) =>
      callApi(() => _dio.patch<void>('/users/me/profile', data: {'theme': theme}));

  Future<void> updateTimezone(String timezone) =>
      callApi(() => _dio.patch<void>('/users/me/profile', data: {'timezone': timezone}));
}
