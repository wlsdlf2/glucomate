import 'dart:convert';
import 'dart:typed_data';

import 'package:dio/dio.dart';

/// 실제 네트워크 없이 dio 요청에 답하는 가짜 서버.
class FakeServer implements HttpClientAdapter {
  FakeServer(this.handle);

  /// 요청 하나에 대한 응답. [json]으로 만든다
  final Future<ResponseBody> Function(RequestOptions request) handle;

  /// 받은 요청 (순서대로)
  final requests = <RequestOptions>[];

  @override
  Future<ResponseBody> fetch(
    RequestOptions options,
    Stream<Uint8List>? requestStream,
    Future<void>? cancelFuture,
  ) {
    requests.add(options);
    return handle(options);
  }

  @override
  void close({bool force = false}) {}
}

ResponseBody json(int status, Object? body) => ResponseBody.fromString(
  jsonEncode(body),
  status,
  headers: {
    Headers.contentTypeHeader: [Headers.jsonContentType],
  },
);

ResponseBody errorJson(int status, String code) => json(status, {
  'code': code,
  'message': '$code 문구',
  'traceId': 'trace-$code',
});
