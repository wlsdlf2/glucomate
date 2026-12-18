import 'dart:async';

/// 인터셉터가 세션에 보내는 알림. 아무 provider에도 기대지 않아서
/// dio → 세션 → dio 같은 provider 순환 없이 dio와 세션을 잇는다.
enum AuthSignal { sessionExpired, consentRequired }

class AuthSignals {
  final _controller = StreamController<AuthSignal>.broadcast(sync: true);

  Stream<AuthSignal> get stream => _controller.stream;

  void send(AuthSignal signal) => _controller.add(signal);

  void dispose() => _controller.close();
}
