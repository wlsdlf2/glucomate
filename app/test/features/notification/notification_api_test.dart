import 'package:dio/dio.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:glucomate/features/notification/notification_api.dart';

void main() {
  test('알림 응답의 알림 id는 경로에 넣기 전에 인코딩한다 (푸시 페이로드 값)', () async {
    final paths = <String>[];
    final dio = Dio(BaseOptions(baseUrl: 'http://localhost/api/v1'))
      ..interceptors.add(
        InterceptorsWrapper(
          onRequest: (options, handler) {
            paths.add(options.uri.path);
            handler.resolve(Response<void>(requestOptions: options, statusCode: 204));
          },
        ),
      );

    await NotificationApi(dio).respond('../users/me?x=1', 'OPENED');

    expect(paths, ['/api/v1/notifications/..%2Fusers%2Fme%3Fx%3D1/responses']);
  });
}
