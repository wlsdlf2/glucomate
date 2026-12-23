import 'package:dio/dio.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:glucomate/features/outbox/outbox.dart';
import 'package:glucomate/features/outbox/outbox_providers.dart';

void main() {
  test('기록은 POST로, 복약 체크는 PUT으로 보낸다', () async {
    final sent = <String>[];
    final dio = Dio(BaseOptions(baseUrl: 'http://test'))
      ..interceptors.add(
        InterceptorsWrapper(
          onRequest: (options, handler) {
            sent.add('${options.method} ${options.path}');
            handler.resolve(Response(requestOptions: options, data: <String, dynamic>{}));
          },
        ),
      );

    for (final kind in OutboxKind.values) {
      await sendOutbox(dio, kind, const {});
    }

    expect(sent, ['POST /glucose-records', 'POST /meal-records', 'POST /exercise-records', 'PUT /medication-logs']);
  });
}
