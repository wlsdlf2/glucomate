import 'package:flutter_test/flutter_test.dart';
import 'package:glucomate/core/api/api_exception.dart';
import 'package:glucomate/core/api/call_api.dart';

void main() {
  group('응답 형식이 예상과 다르면 서버 오류로 본다 (화면이 멈추지 않게, PR #43 리뷰)', () {
    test('필드 타입이 다르면', () async {
      final call = callApi<List<dynamic>>(() async => (<String, dynamic>{'items': 'x'})['items'] as List<dynamic>);

      await expectLater(
        call,
        throwsA(
          isA<ServerException>()
              .having((e) => e.code, 'code', 'UNEXPECTED_RESPONSE')
              .having((e) => e.message, 'message', '일시적인 문제가 생겼어요. 잠시 후 다시 시도해 주세요.'),
        ),
      );
    });

    test('날짜 같은 값을 읽지 못하면', () async {
      await expectLater(
        callApi(() async => DateTime.parse('어제')),
        throwsA(isA<ServerException>().having((e) => e.code, 'code', 'UNEXPECTED_RESPONSE')),
      );
    });
  });
}
