import 'dart:async';

import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:glucomate/core/api/api_exception.dart';
import 'package:glucomate/core/connectivity.dart';

void main() {
  late StreamController<void> online;
  late ProviderContainer container;
  late int calls;
  Object? failure;

  final value = FutureProvider<int>(
    (ref) => loadOnline(ref, () async {
      calls++;
      if (failure != null) throw failure!;
      return calls;
    }),
    retry: (retryCount, error) => null,
  );

  setUp(() {
    calls = 0;
    failure = null;
    online = StreamController<void>.broadcast();
    container = ProviderContainer(overrides: [connectivityChangesProvider.overrideWithValue(online.stream)]);
    addTearDown(online.close);
    addTearDown(container.dispose);
  });

  Future<void> reconnect() async {
    online.add(null);
    await pumpEventQueue();
  }

  test('연결 오류로 끝난 데이터는 연결이 돌아오면 다시 불러온다', () async {
    failure = const NetworkException();
    container.listen(value, (_, _) {}, onError: (_, _) {});
    await pumpEventQueue();
    expect(container.read(value).hasError, isTrue);

    failure = null;
    await reconnect();

    expect(container.read(value).value, 2);
    await reconnect();
    expect(calls, 2);
  });

  test('이미 불러온 데이터는 연결이 바뀌어도 그대로 둔다', () async {
    container.listen(value, (_, _) {});
    await pumpEventQueue();

    await reconnect();

    expect(calls, 1);
  });
}
