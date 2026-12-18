import 'package:dio/dio.dart';

/// 서버 호출 실패를 화면이 다루기 쉬운 형태로 바꾼 예외.
///
/// 요청 · 응답 본문(혈당 수치, 메모 등 건강정보)은 담지 않는다.
sealed class ApiException implements Exception {
  const ApiException(this.message);

  /// 사용자에게 보여 줄 문구
  final String message;

  static ApiException fromDio(DioException e) {
    switch (e.type) {
      case DioExceptionType.connectionError:
      case DioExceptionType.connectionTimeout:
      case DioExceptionType.sendTimeout:
      case DioExceptionType.receiveTimeout:
      case DioExceptionType.transformTimeout:
        return const NetworkException();
      case DioExceptionType.cancel:
        return const CancelledException();
      case DioExceptionType.badResponse:
      case DioExceptionType.badCertificate:
      case DioExceptionType.unknown:
        final response = e.response;
        if (response == null) return const NetworkException();
        return ServerException._fromResponse(response.statusCode ?? 0, response.data);
    }
  }
}

/// 서버가 응답한 에러. [code]는 API 명세의 에러 코드.
final class ServerException extends ApiException {
  const ServerException({
    required this.statusCode,
    required this.code,
    required String message,
    this.traceId,
    this.fieldErrors = const [],
  }) : super(message);

  /// 응답을 받았지만 형식이 예상과 달라 읽지 못함 (서버 · 앱 버전 차이 등)
  factory ServerException.unexpectedResponse() =>
      const ServerException(statusCode: 200, code: 'UNEXPECTED_RESPONSE', message: _serverFailure);

  factory ServerException._fromResponse(int statusCode, Object? body) {
    if (body is Map && body['code'] is String && body['message'] is String) {
      final errors = body['errors'];
      return ServerException(
        statusCode: statusCode,
        code: body['code'] as String,
        message: body['message'] as String,
        traceId: body['traceId'] as String?,
        fieldErrors: errors is List
            ? errors.whereType<Map>().map(FieldError._fromJson).toList(growable: false)
            : const [],
      );
    }
    return statusCode >= 500
        ? ServerException(statusCode: statusCode, code: 'INTERNAL_ERROR', message: _serverFailure)
        : ServerException(statusCode: statusCode, code: 'UNKNOWN', message: _requestFailure);
  }

  static const _serverFailure = '일시적인 문제가 생겼어요. 잠시 후 다시 시도해 주세요.';
  static const _requestFailure = '요청을 처리하지 못했어요. 잠시 후 다시 시도해 주세요.';

  final int statusCode;
  final String code;
  final String? traceId;
  final List<FieldError> fieldErrors;

  @override
  String toString() => 'ServerException($statusCode $code, traceId: $traceId)';
}

/// 서버에 닿지 못함 (연결 실패 · 타임아웃)
final class NetworkException extends ApiException {
  const NetworkException() : super('인터넷 연결을 확인해 주세요.');

  @override
  String toString() => 'NetworkException';
}

/// 요청을 앱이 취소함. 화면에 오류로 보여 주지 않는다.
final class CancelledException extends ApiException {
  const CancelledException() : super('요청을 취소했어요.');

  @override
  String toString() => 'CancelledException';
}

/// 입력 칸 하나의 오류 (`errors` 항목)
final class FieldError {
  const FieldError({required this.field, required this.code, required this.message});

  factory FieldError._fromJson(Map json) => FieldError(
    field: json['field'] as String? ?? '',
    code: json['code'] as String? ?? '',
    message: json['message'] as String? ?? '',
  );

  final String field;
  final String code;
  final String message;
}
