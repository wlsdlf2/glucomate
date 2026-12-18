import 'package:dio/dio.dart';

import 'api_exception.dart';

/// dio 호출의 [DioException]을 [ApiException]으로 바꿔 던진다.
Future<T> callApi<T>(Future<T> Function() request) async {
  try {
    return await request();
  } on DioException catch (e) {
    throw ApiException.fromDio(e);
  }
}
