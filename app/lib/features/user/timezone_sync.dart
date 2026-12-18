import '../../core/api/api_exception.dart';
import 'user_api.dart';

/// 기기 타임존이 프로필과 다르면 저장한다. 하루 · 끼니 구분은 사용자가 있는 곳 기준.
///
/// 실패해도 앱 시작을 막지 않는다 (다음 시작 때 다시 시도).
class TimezoneSync {
  TimezoneSync({required this._userApi, required this._deviceTimezone});

  final UserApi _userApi;
  final Future<String?> Function() _deviceTimezone;

  Future<void> run() async {
    final String? device;
    try {
      device = await _deviceTimezone();
    } catch (_) {
      return;
    }
    if (device == null || device.isEmpty) return;

    try {
      if (await _userApi.timezone() != device) await _userApi.updateTimezone(device);
    } on ApiException {
      // 서버가 받지 않는 값(고정 오프셋 등)이거나 오프라인
    }
  }
}
