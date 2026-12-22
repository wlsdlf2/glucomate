import 'dart:async';
import 'dart:convert';

import 'package:flutter/foundation.dart';

import '../../core/api/api_exception.dart';
import 'outbox.dart';
import 'outbox_store.dart';

/// 큐에 쌓인 기록을 순서대로 보낸다. 한 번에 한 전송만 돌고, 실패하면 다음 시도 시각에 다시 깨어난다.
/// 화면은 [items]를 듣고 '보내는 중' · '보내지 못함'을 그린다
class OutboxSender extends ChangeNotifier {
  OutboxSender({
    required this._store,
    required this._clock,
    required this._currentUserId,
    required this._post,
    Timer Function(Duration delay, void Function() callback)? schedule,
    this._onSent,
  }) : _schedule = schedule ?? Timer.new;

  final OutboxStore _store;
  final DateTime Function() _clock;
  final Future<int?> Function() _currentUserId;
  final Future<Map<String, dynamic>?> Function(OutboxKind, Map<String, dynamic>) _post;
  final Timer Function(Duration, void Function()) _schedule;
  final void Function(OutboxItem, Map<String, dynamic>?)? _onSent;

  List<OutboxItem> _items = const [];

  Future<void>? _running;

  /// 저장 화면이 결과를 기다리는 멱등 키와 그 결과
  final _watched = <String>{};
  final _outcomes = <String, _Outcome>{};
  var _again = false;
  Timer? _timer;

  /// 지금 사용자의 못 보낸 기록 (넣은 순서)
  List<OutboxItem> get items => _items;

  int get failedCount => _items.where((i) => i.state == OutboxState.failed).length;

  /// 사용자가 골라야 하는 기록: 서버가 거절했거나 30일 넘게 못 보낸 것
  List<OutboxItem> needsAttention(DateTime now) =>
      _items.where((i) => i.state == OutboxState.failed || i.isStale(now)).toList();

  /// 기기 큐를 다시 읽는다 (보내지는 않음)
  Future<void> load() async => _refresh(await _currentUserId());

  /// 돌고 있는 전송이 끝날 때까지
  Future<void> get idle => _running ?? Future.value();

  /// 큐에 넣고 바로 보내기를 시작한다 (기다리지 않음)
  Future<OutboxItem> enqueue(OutboxKind kind, Map<String, dynamic> body) async {
    final item = await _add(kind, body);
    unawaited(flush());
    return item;
  }

  /// 저장 화면용: 큐에 넣고 바로 보내 본다. 보내지면 서버 응답, 못 보내 큐에 남으면 null.
  /// 서버가 거절하면(4xx) 큐에서 빼고 오류를 던진다 (화면이 고쳐서 다시 저장)
  Future<Map<String, dynamic>?> submit(OutboxKind kind, Map<String, dynamic> body) async {
    // 큐에 넣기 전에 지켜보기 시작한다: 이미 돌고 있는 전송이 먼저 보내도 결과를 놓치지 않게
    final key = body['clientRequestId'] as String;
    _watched.add(key);
    final OutboxItem item;
    try {
      item = await _add(kind, body);
      await flush();
    } finally {
      _watched.remove(key);
    }
    switch (_outcomes.remove(key)) {
      case _Sent(:final response):
        return response;
      case _Refused(:final error):
        await _store.remove(item.id);
        await _refresh(await _currentUserId());
        throw error;
      case null:
        return null;
    }
  }

  /// 같은 멱등 키가 이미 큐에 있으면(같은 내용을 다시 저장) 새로 넣지 않고 지금 보낼 차례로 되돌린다
  Future<OutboxItem> _add(OutboxKind kind, Map<String, dynamic> body) async {
    final userId = await _currentUserId();
    final key = body['clientRequestId'] as String;
    final existing = (await _store.all()).where((i) => i.clientRequestId == key).firstOrNull;
    final OutboxItem item;
    if (existing != null) {
      item = existing.retryNow(_clock());
      await _store.update(item);
    } else {
      item = await _store.add(
        NewOutboxItem(
          // 세션이 만료된 사이면 이 기기에서 마지막으로 로그인했던 사용자. 그마저 모르면 주인 없음:
          // 다음에 누가 로그인하든 넘기지 않고 지운다 (다른 사람 계정에 들어가지 않게)
          userId: userId ?? await _store.lastUserId() ?? OutboxItem.unowned,
          kind: kind,
          clientRequestId: key,
          body: body,
          createdAt: _clock(),
        ),
      );
    }
    await _refresh(userId);
    return item;
  }

  /// 보낼 차례인 기록을 보낸다. 이미 돌고 있으면 끝난 뒤 한 번 더 돈다
  Future<void> flush() {
    if (_running != null) {
      _again = true;
      return _running!;
    }
    final run = _loop().whenComplete(() => _running = null);
    _running = run;
    return run;
  }

  Future<void> retry(int id) async {
    final item = _items.where((i) => i.id == id).firstOrNull;
    if (item == null) return;
    await _store.update(item.retryNow(_clock()));
    await _refresh(await _currentUserId());
    unawaited(flush());
  }

  Future<void> discard(int id) async {
    await _store.remove(id);
    await _refresh(await _currentUserId());
  }

  /// 기기에 있는 기록을 모두 지운다 (탈퇴)
  Future<void> clear() async {
    _timer?.cancel();
    for (final item in await _store.all()) {
      await _store.remove(item.id);
    }
    _items = const [];
    notifyListeners();
  }

  Future<void> _loop() async {
    do {
      _again = false;
      await _sendDue();
    } while (_again);
  }

  Future<void> _sendDue() async {
    _timer?.cancel();
    final userId = await _currentUserId();
    await _refresh(userId);
    if (userId == null) return;

    var paused = false;
    try {
      for (final item in dueItems(_items, _clock())) {
        final failure = await _send(item);
        if (failure == null || failure is Rejected) continue;
        if (failure is PauseQueue) {
          // 세션 만료 · 동의 필요: 로그인 · 동의 뒤 다시
          paused = true;
        }
        // 일시 실패도 이번 회차는 멈춘다: 뒤 건도 같은 이유로 실패하기 쉽고, 넣은 순서를 지킨다
        break;
      }
    } finally {
      await _refresh(userId);
      final wakeUp = paused ? null : nextWakeUp(_items, _clock());
      if (wakeUp != null) {
        _timer = _schedule(wakeUp.difference(_clock()), () => unawaited(flush()));
      }
    }
  }

  /// 한 건을 보낸다. 보내지면 null, 아니면 실패 종류 (상태는 저장소에 반영)
  Future<SendFailure?> _send(OutboxItem item) async {
    final Map<String, dynamic>? response;
    try {
      response = await _post(item.kind, item.body);
    } on ApiException catch (error) {
      final failure = outcomeOf(error);
      if (failure is Rejected && _watched.contains(item.clientRequestId)) {
        _outcomes[item.clientRequestId] = _Refused(error);
      }
      return _failed(item, failure);
    } on Object {
      // 뜻밖의 오류(응답 해석 등)도 일시 실패로 보고 다시 시도한다 (큐가 멈추지 않게)
      return _failed(item, const RetryLater());
    }
    return _sent(item, response);
  }

  Future<SendFailure> _failed(OutboxItem item, SendFailure failure) async {
    final next = afterFailure(item, failure, _clock());
    if (next != null) await _store.update(next);
    return failure;
  }

  /// 서버가 받은 뒤의 처리. 여기서 나는 오류는 전송 실패가 아니다 (다시 보내지 않는다)
  Future<SendFailure?> _sent(OutboxItem item, Map<String, dynamic>? response) async {
    await _store.remove(item.id);
    if (_watched.contains(item.clientRequestId)) _outcomes[item.clientRequestId] = _Sent(response);
    try {
      _onSent?.call(item, response);
    } on Object catch (error, stack) {
      // 화면 새로 고침 같은 후속 처리일 뿐이라 큐를 멈추지 않는다
      FlutterError.reportError(FlutterErrorDetails(exception: error, stack: stack, library: 'outbox'));
    }
    return null;
  }

  Future<void> _refresh(int? userId) async {
    if (userId != null) {
      if (await _store.lastUserId() != userId) await _store.saveLastUserId(userId);
      // 이전 사용자 · 주인 없는 기록은 지운다
      await _store.removeOtherUsers(userId);
    }
    final all = await _store.all();
    final owner = userId ?? await _store.lastUserId();
    _items = owner == null ? all : all.where((i) => i.userId == owner).toList();
    notifyListeners();
  }

  @override
  void dispose() {
    _timer?.cancel();
    super.dispose();
  }
}

sealed class _Outcome {
  const _Outcome();
}

final class _Sent extends _Outcome {
  const _Sent(this.response);

  final Map<String, dynamic>? response;
}

final class _Refused extends _Outcome {
  const _Refused(this.error);

  final ApiException error;
}

/// Access 토큰(JWT)의 `sub`에서 사용자 ID를 읽는다. 서명은 확인하지 않는다 (기기에 저장된 우리 토큰)
int? userIdOf(String? accessToken) {
  if (accessToken == null) return null;
  final parts = accessToken.split('.');
  if (parts.length != 3) return null;
  try {
    final payload = jsonDecode(utf8.decode(base64Url.decode(base64Url.normalize(parts[1]))));
    return payload is Map<String, dynamic> ? int.tryParse('${payload['sub']}') : null;
  } on FormatException {
    return null;
  }
}
