import 'package:dio/dio.dart';

import '../../core/api/call_api.dart';
import '../consent/consent_form.dart';
import '../consent/consent_status.dart';
import 'user_profile.dart';

class UserApi {
  UserApi(this._dio);

  final Dio _dio;

  /// 필수 동의를 마쳤는지 (`GET /users/me/consents`)
  Future<bool> requiredConsentsCompleted() => callApi(() async {
    final response = await _dio.get<Map<String, dynamic>>('/users/me/consents');
    return response.data!['requiredCompleted'] as bool;
  });

  /// 항목별 동의 현황 (`GET /users/me/consents`)
  Future<ConsentStatus> consents() => callApi(() async {
    final response = await _dio.get<Map<String, dynamic>>('/users/me/consents');
    return ConsentStatus.fromJson(response.data!);
  });

  /// 항목 하나를 철회하거나 다시 동의한다
  Future<ConsentStatus> changeConsent(ConsentType type, {required bool agreed}) => callApi(() async {
    final response = await _dio.post<Map<String, dynamic>>(
      '/users/me/consents',
      data: {
        'consents': [
          {'type': type.code, 'version': consentVersion, 'agreed': agreed},
        ],
      },
    );
    return ConsentStatus.fromJson(response.data!);
  });

  /// 동의를 저장하고, 필수 동의를 마쳤는지 돌려준다
  Future<bool> saveConsents(ConsentForm form) => callApi(() async {
    final response = await _dio.post<Map<String, dynamic>>('/users/me/consents', data: form.toRequest());
    return response.data!['requiredCompleted'] as bool;
  });

  /// 남은 온보딩(기본 정보 · 생활 시간 · 알림 · 테마)을 마쳤는지
  Future<bool> onboardingCompleted() => callApi(() async {
    final response = await _dio.get<Map<String, dynamic>>('/users/me');
    return response.data!['onboardingCompleted'] as bool? ?? true;
  });

  /// 온보딩 완료 (다시 보내도 그대로, 처음이면 시작 선물)
  Future<void> completeOnboarding() => callApi(() => _dio.post<void>('/users/me/onboarding'));

  /// 탈퇴. 서버의 모든 기록이 바로 지워지고 되돌릴 수 없다
  Future<void> withdraw() => callApi(() => _dio.delete<void>('/users/me'));

  Future<UserProfile> profile() => callApi(() async {
    final response = await _dio.get<Map<String, dynamic>>('/users/me');
    return UserProfile.fromJson(response.data!['profile'] as Map<String, dynamic>);
  });

  /// 보낸 항목만 바꾼다 (안 먹는 끼니는 skippedMeals)
  Future<UserProfile> updateProfile(Map<String, dynamic> change) => callApi(() async {
    final response = await _dio.patch<Map<String, dynamic>>('/users/me/profile', data: change);
    return UserProfile.fromJson(response.data!['profile'] as Map<String, dynamic>);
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
