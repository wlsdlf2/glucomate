import 'package:connectivity_plus/connectivity_plus.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import 'api/api_exception.dart';

/// 네트워크가 바뀔 때마다 (테스트에서는 빈 스트림으로 바꾼다)
final connectivityChangesProvider = Provider<Stream<void>>(
  (ref) => Connectivity().onConnectivityChanged.where((results) => !results.contains(ConnectivityResult.none)),
);

/// 화면 데이터를 불러온다. 연결 오류로 끝났으면 연결이 돌아왔을 때 다시 불러온다 (성공했거나 서버가 거절한 것은 그대로)
Future<T> loadOnline<T>(Ref ref, Future<T> Function() load) async {
  try {
    return await load();
  } on NetworkException {
    if (ref.mounted) {
      final subscription = ref.read(connectivityChangesProvider).listen((_) => ref.invalidateSelf());
      ref.onDispose(subscription.cancel);
    }
    rethrow;
  }
}
