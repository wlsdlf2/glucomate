import 'package:flutter_test/flutter_test.dart';
import 'package:glucomate/features/notification/notification.dart';

void main() {
  const data = {'type': 'LOW_NOTICE', 'value': '65', 'measuredAt': '2026-12-24T00:00:00.000Z'};

  test('낮은 수치 안내는 경로에 수치를 싣지 않고 값으로 넘긴다', () {
    expect(pushRouteFor(data), '/safety/low');
    final saved = noticeSavedFrom(data)!;
    expect(saved.valueMgDl, 65);
    expect(saved.measuredAt, DateTime.utc(2026, 12, 24));
  });

  test('매우 높은 수치 안내도 경로에 수치를 싣지 않는다', () {
    final high = {...data, 'type': 'HIGH_NOTICE', 'value': '320'};

    expect(pushRouteFor(high), '/safety/very-high');
    expect(noticeSavedFrom(high)!.valueMgDl, 320);
  });

  test('값이 없거나 틀리면 오늘로 간다', () {
    for (final bad in [
      {'type': 'LOW_NOTICE'},
      {'type': 'HIGH_NOTICE'},
      {...data, 'value': 'x'},
      {...data, 'measuredAt': ''},
    ]) {
      expect(pushRouteFor(bad), '/today', reason: '$bad');
    }
  });
}
