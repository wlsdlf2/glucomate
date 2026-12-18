import 'dart:convert';

import 'package:flutter_test/flutter_test.dart';
import 'package:glucomate/features/outbox/outbox_sender.dart';

String jwt(Map<String, dynamic> payload) {
  String part(Map<String, dynamic> json) => base64Url.encode(utf8.encode(jsonEncode(json))).replaceAll('=', '');
  return '${part({'alg': 'HS256'})}.${part(payload)}.sig';
}

void main() {
  test('Access 토큰의 sub에서 사용자 ID를 읽는다 (읽지 못하면 null)', () {
    expect(userIdOf(jwt({'sub': '42'})), 42);
    expect(userIdOf(jwt({'sub': 'abc'})), isNull);
    expect(userIdOf('not-a-jwt'), isNull);
    expect(userIdOf(null), isNull);
  });
}
