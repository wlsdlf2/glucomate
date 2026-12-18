import 'package:dio/dio.dart';

import 'api_exception.dart';

/// dio 호출의 [DioException]을 [ApiException]으로 바꿔 던진다.
/// 응답 형식이 예상과 달라 읽지 못하면(타입 · 날짜 형식) 서버 오류로 본다: 화면은 [ApiException]만 잡는다
Future<T> callApi<T>(Future<T> Function() request) async {
  try {
    return await request();
  } on DioException catch (e) {
    throw ApiException.fromDio(e);
  } on TypeError {
    throw ServerException.unexpectedResponse();
  } on FormatException {
    throw ServerException.unexpectedResponse();
  }
}
