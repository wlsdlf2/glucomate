import 'package:flutter_test/flutter_test.dart';
import 'package:glucomate/features/auth/login_nonce.dart';

void main() {
  test('제공자에는 원래 값의 SHA-256(16진수)을 넘긴다', () {
    expect(LoginNonce('abc').hashed, 'ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad');
  });

  test('만들 때마다 다르고, 32바이트 난수를 담는다', () {
    final first = LoginNonce.generate();

    expect(first.raw, isNot(LoginNonce.generate().raw));
    expect(first.raw, hasLength(64));
  });
}
