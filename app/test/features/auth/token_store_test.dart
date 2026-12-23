import 'package:flutter_secure_storage/flutter_secure_storage.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:glucomate/features/auth/token_store.dart';
import 'package:mocktail/mocktail.dart';

class _MockStorage extends Mock implements FlutterSecureStorage {}

void main() {
  test('다시 읽으면 다른 isolate(알림 버튼 처리)가 바꾼 토큰을 본다', () async {
    final storage = _MockStorage();
    var version = 1;
    when(() => storage.read(key: any(named: 'key'))).thenAnswer((i) async => '${i.namedArguments[#key]}-$version');
    final store = SecureTokenStore(storage);
    final first = await store.read();

    version = 2;
    expect(await store.read(), first);
    await store.reload();

    expect((await store.read())!.refreshToken, 'auth.refreshToken-2');
  });
}
