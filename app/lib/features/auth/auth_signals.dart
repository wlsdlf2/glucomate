import 'dart:async';

/// 인터셉터가 세션에 보내는 알림. 아무 provider에도 기대지 않아서
/// dio → 세션 → dio 같은 provider 순환 없이 dio와 세션을 잇는다.
enum AuthSignal { sessionExpired, consentRequired }

///
/// 듣는 쪽(세션)이 없을 때 온 신호는 버려진다. 라우터가 앱 시작부터 세션을 듣고 있고,
/// 나중에 만들어진 세션도 시작할 때 토큰 저장소 · 동의 현황으로 상태를 정하므로 놓쳐도 된다.
class AuthSignals {
  final _controller = StreamController<AuthSignal>.broadcast(sync: true);

  Stream<AuthSignal> get stream => _controller.stream;

  void send(AuthSignal signal) => _controller.add(signal);

  void dispose() => _controller.close();
}
