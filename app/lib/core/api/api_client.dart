import 'package:dio/dio.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../features/auth/auth_interceptor.dart';
import '../../features/auth/auth_providers.dart';
import '../config/app_config.dart';

/// 요청 · 응답 본문을 로그로 남기는 인터셉터(LogInterceptor 등)는 붙이지 않는다 (건강정보).
Dio _createDio() => Dio(
  BaseOptions(
    baseUrl: AppConfig.apiBaseUrl,
    connectTimeout: const Duration(seconds: 10),
    receiveTimeout: const Duration(seconds: 15),
    sendTimeout: const Duration(seconds: 15),
    contentType: Headers.jsonContentType,
  ),
);

/// 토큰 없이 보내는 요청용 (로그인 · 토큰 갱신)
final plainDioProvider = Provider<Dio>((ref) {
  final dio = _createDio();
  ref.onDispose(dio.close);
  return dio;
});

/// 서버 호출용. Access 토큰을 붙이고 만료되면 갱신한다
final Provider<Dio> dioProvider = Provider<Dio>((ref) {
  final dio = _createDio();
  dio.interceptors.add(
    AuthInterceptor(
      dio: dio,
      store: ref.watch(tokenStoreProvider),
      refresh: (refreshToken) => ref.read(authApiProvider).refresh(refreshToken),
      onSessionExpired: () => ref.read(sessionProvider).expired(),
      onConsentRequired: () => ref.read(sessionProvider).consentRequired(),
    ),
  );
  ref.onDispose(dio.close);
  return dio;
});
