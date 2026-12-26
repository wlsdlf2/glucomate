import 'dart:convert';
import 'dart:math';

import 'package:crypto/crypto.dart';

/// ID 토큰 재사용을 막는 값. 제공자(Google · Apple)에는 [hashed]를 넘기고 서버에는 [raw]를 보낸다.
/// 서버는 토큰에 담긴 값이 [raw]의 SHA-256인지 확인한다.
class LoginNonce {
  LoginNonce(this.raw);

  factory LoginNonce.generate() {
    final random = Random.secure();
    return LoginNonce(List.generate(32, (_) => random.nextInt(256).toRadixString(16).padLeft(2, '0')).join());
  }

  final String raw;

  String get hashed => sha256.convert(utf8.encode(raw)).toString();
}
