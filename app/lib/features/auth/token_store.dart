import 'package:flutter/foundation.dart';
import 'package:flutter_secure_storage/flutter_secure_storage.dart';

@immutable
class Tokens {
  const Tokens({required this.accessToken, required this.refreshToken});

  final String accessToken;
  final String refreshToken;

  @override
  bool operator ==(Object other) =>
      other is Tokens && other.accessToken == accessToken && other.refreshToken == refreshToken;

  @override
  int get hashCode => Object.hash(accessToken, refreshToken);

  /// 토큰 값은 로그에 남기지 않는다
  @override
  String toString() => 'Tokens(***)';
}

abstract interface class TokenStore {
  Future<Tokens?> read();

  /// 다음 [read]는 저장소에서 다시 읽는다 (다른 isolate가 갱신했을 수 있음)
  Future<void> reload();

  Future<void> save(Tokens tokens);
  Future<void> clear();
}

/// Android 키스토어 · iOS 키체인에 저장. 읽은 값은 메모리에 두고 요청마다 다시 읽지 않는다.
class SecureTokenStore implements TokenStore {
  SecureTokenStore([this._storage = const FlutterSecureStorage()]);

  static const _accessKey = 'auth.accessToken';
  static const _refreshKey = 'auth.refreshToken';

  final FlutterSecureStorage _storage;
  Tokens? _cached;
  bool _loaded = false;

  @override
  Future<Tokens?> read() async {
    if (_loaded) return _cached;
    final access = await _storage.read(key: _accessKey);
    final refresh = await _storage.read(key: _refreshKey);
    _cached = access != null && refresh != null ? Tokens(accessToken: access, refreshToken: refresh) : null;
    _loaded = true;
    return _cached;
  }

  @override
  Future<void> reload() async => _loaded = false;

  @override
  Future<void> save(Tokens tokens) async {
    _cached = tokens;
    _loaded = true;
    await _storage.write(key: _accessKey, value: tokens.accessToken);
    await _storage.write(key: _refreshKey, value: tokens.refreshToken);
  }

  @override
  Future<void> clear() async {
    _cached = null;
    _loaded = true;
    await _storage.delete(key: _accessKey);
    await _storage.delete(key: _refreshKey);
  }
}
