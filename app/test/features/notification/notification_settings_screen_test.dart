import 'package:flutter_test/flutter_test.dart';
import 'package:glucomate/features/notification/notification.dart';
import 'package:glucomate/features/notification/notification_settings_screen.dart';
import 'package:material_ui/material_ui.dart';
import 'package:mocktail/mocktail.dart';

import '../../support/screen_harness.dart';

NotificationSettings _settings({bool fasting = true, List<Map<String, dynamic>> reduced = const []}) =>
    NotificationSettings.fromJson({
      'items': [
        {'type': 'MEDICATION', 'enabled': true},
        {'type': 'FASTING', 'enabled': fasting},
        {'type': 'POST_MEAL', 'enabled': true},
        {'type': 'MEAL_CHECK', 'enabled': true},
        {'type': 'MISSION', 'enabled': true},
      ],
      'reduced': reduced,
    });

void main() {
  late MockNotificationApi api;

  setUp(() {
    api = MockNotificationApi();
    when(() => api.settings()).thenAnswer((_) async => _settings());
    when(() => api.change(any(), any())).thenAnswer((_) async => _settings(fasting: false));
    when(() => api.resetFrequency()).thenAnswer((_) async => _settings());
  });

  testWidgets('유형마다 켜기 · 끄기, 끄면 서버에 바꾼다', (tester) async {
    await pumpScreen(tester, const NotificationSettingsScreen(), notificationApi: api, pushed: true);

    expect(find.text('복약'), findsOneWidget);
    expect(find.text('끼니 확인'), findsOneWidget);
    expect(find.text('답이 없던 알림을 줄였어요'), findsNothing);
    await tester.tap(find.byKey(const Key('notify-FASTING')));
    await tester.pumpAndSettle();

    verify(() => api.change('FASTING', false)).called(1);
  });

  testWidgets('줄어든 알림이 있으면 알리고, 원래대로 되돌릴 수 있다', (tester) async {
    when(() => api.settings()).thenAnswer(
      (_) async => _settings(
        reduced: [
          {'key': 'MEAL_CHECK:DINNER', 'type': 'MEAL_CHECK', 'mealType': 'DINNER', 'level': 'HALF'},
        ],
      ),
    );
    await pumpScreen(tester, const NotificationSettingsScreen(), notificationApi: api, pushed: true);

    expect(find.text('답이 없던 알림을 줄였어요'), findsOneWidget);
    expect(find.text('저녁 끼니 확인 · 이틀에 한 번'), findsOneWidget);
    await tester.tap(find.byKey(const Key('reset-frequency')));
    await tester.pumpAndSettle();

    verify(() => api.resetFrequency()).called(1);
  });

  testWidgets('알림 문구에는 수치 · 약 이름을 넣지 않는다는 안내 (하루 상한 숫자는 서버 설정이라 적지 않음)', (tester) async {
    await pumpScreen(tester, const NotificationSettingsScreen(), notificationApi: api, pushed: true);

    expect(find.textContaining('수치'), findsOneWidget);
    expect(find.textContaining('4번'), findsNothing);
  });

  testWidgets('바꾸기가 예상 밖 오류로 실패해도 안내하고 설정을 다시 읽는다', (tester) async {
    when(() => api.change(any(), any())).thenThrow(const FormatException('bad'));
    await pumpScreen(tester, const NotificationSettingsScreen(), notificationApi: api, pushed: true);

    await tester.tap(find.byKey(const Key('notify-FASTING')));
    await tester.pumpAndSettle();

    expect(tester.takeException(), isNull);
    verify(() => api.settings()).called(2);
    expect(find.text('알림 설정을 바꾸지 못했어요. 잠시 뒤 다시 해 주세요'), findsOneWidget);
  });
}
