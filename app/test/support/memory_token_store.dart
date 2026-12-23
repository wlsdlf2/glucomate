import 'package:glucomate/features/auth/token_store.dart';

/// 메모리에만 두는 토큰 저장소 (테스트용)
class MemoryTokenStore implements TokenStore {
  MemoryTokenStore([this.tokens]);

  Tokens? tokens;

  @override
  Future<Tokens?> read() async => tokens;

  @override
  Future<void> reload() async {}

  @override
  Future<void> save(Tokens tokens) async => this.tokens = tokens;

  @override
  Future<void> clear() async => tokens = null;
}
