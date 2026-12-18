import 'package:dio/dio.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:glucomate/core/api/api_exception.dart';

void main() {
  final request = RequestOptions(path: '/glucose-records');

  DioException responseError(int status, Object? body) => DioException(
    requestOptions: request,
    type: DioExceptionType.badResponse,
    response: Response(requestOptions: request, statusCode: status, data: body),
  );

  group('서버가 에러 응답을 보내면', () {
    test('code · message · traceId를 그대로 담는다', () {
      final error = ApiException.fromDio(
        responseError(409, {
          'code': 'IDEMPOTENCY_KEY_CONFLICT',
          'message': '같은 요청 번호로 다른 내용을 보냈어요.',
          'traceId': 'abc123',
        }),
      );

      expect(error, isA<ServerException>());
      final server = error as ServerException;
      expect(server.statusCode, 409);
      expect(server.code, 'IDEMPOTENCY_KEY_CONFLICT');
      expect(server.message, '같은 요청 번호로 다른 내용을 보냈어요.');
      expect(server.traceId, 'abc123');
      expect(server.fieldErrors, isEmpty);
    });

    test('errors가 있으면 칸별 오류 목록으로 담는다', () {
      final error = ApiException.fromDio(
        responseError(400, {
          'code': 'VALIDATION_FAILED',
          'message': '입력값을 확인해 주세요.',
          'traceId': 't1',
          'errors': [
            {
              'field': 'valueMgDl',
              'code': 'OUT_OF_RANGE',
              'message': '20~600 사이로 적어 주세요.',
            },
          ],
        }),
      ) as ServerException;

      expect(error.fieldErrors, hasLength(1));
      expect(error.fieldErrors.single.field, 'valueMgDl');
      expect(error.fieldErrors.single.code, 'OUT_OF_RANGE');
      expect(error.fieldErrors.single.message, '20~600 사이로 적어 주세요.');
    });

    test('본문이 에러 형식이 아니고 5xx면 INTERNAL_ERROR로 본다', () {
      final error = ApiException.fromDio(
        responseError(502, '<html>Bad Gateway</html>'),
      ) as ServerException;

      expect(error.statusCode, 502);
      expect(error.code, 'INTERNAL_ERROR');
      expect(error.message, '일시적인 문제가 생겼어요. 잠시 후 다시 시도해 주세요.');
      expect(error.traceId, isNull);
    });

    test('본문이 에러 형식이 아니고 4xx면 UNKNOWN으로 본다', () {
      final error =
          ApiException.fromDio(responseError(418, null)) as ServerException;

      expect(error.code, 'UNKNOWN');
      expect(error.message, '요청을 처리하지 못했어요. 잠시 후 다시 시도해 주세요.');
    });
  });

  group('서버에 닿지 못하면', () {
    for (final type in [
      DioExceptionType.connectionError,
      DioExceptionType.connectionTimeout,
      DioExceptionType.sendTimeout,
      DioExceptionType.receiveTimeout,
      DioExceptionType.transformTimeout,
    ]) {
      test('$type은 네트워크 오류다', () {
        final error = ApiException.fromDio(
          DioException(requestOptions: request, type: type),
        );

        expect(error, isA<NetworkException>());
        expect(error.message, '인터넷 연결을 확인해 주세요.');
      });
    }
  });

  test('응답 없는 인증서 오류는 네트워크 오류로 본다 (공용 와이파이 로그인 페이지 등)', () {
    final error = ApiException.fromDio(
      DioException(
        requestOptions: request,
        type: DioExceptionType.badCertificate,
      ),
    );

    expect(error, isA<NetworkException>());
  });

  test('요청을 취소하면 취소로 구분한다', () {
    final error = ApiException.fromDio(
      DioException(requestOptions: request, type: DioExceptionType.cancel),
    );

    expect(error, isA<CancelledException>());
  });

  test('예외 문자열에는 요청 · 응답 본문이 들어가지 않는다 (건강정보가 로그에 남지 않게)', () {
    final dio = DioException(
      requestOptions: RequestOptions(
        path: '/glucose-records',
        data: {'valueMgDl': 287, 'memo': '야식 먹음'},
      ),
      type: DioExceptionType.badResponse,
      response: Response(
        requestOptions: request,
        statusCode: 400,
        data: {
          'code': 'VALIDATION_FAILED',
          'message': '입력값을 확인해 주세요.',
          'traceId': 't1',
          'errors': [
            {'field': 'memo', 'code': 'TOO_LONG', 'message': '메모가 너무 길어요.'},
          ],
        },
      ),
    );

    final text = ApiException.fromDio(dio).toString();

    expect(text, isNot(contains('287')));
    expect(text, isNot(contains('야식')));
    expect(text, contains('VALIDATION_FAILED'));
    expect(text, contains('t1'));
  });
}
