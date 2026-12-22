import 'package:flutter_test/flutter_test.dart';
import 'package:glucomate/features/notification/notification.dart';

void main() {
  group('알림을 누르면 갈 화면', () {
    test('공복 · 식후는 혈당 적기(측정 구분을 골라 둠), 끼니 확인은 그 끼니 식사 적기, 그 밖은 홈', () {
      expect(pushRouteFor({'type': 'FASTING'}), '/write/glucose?context=FASTING');
      expect(pushRouteFor({'type': 'POST_MEAL', 'mealType': 'LUNCH'}), '/write/glucose?context=AFTER_MEAL');
      expect(pushRouteFor({'type': 'MEAL_CHECK', 'mealType': 'DINNER'}), '/write/meal?mealType=DINNER');
      expect(pushRouteFor({'type': 'MEDICATION'}), '/today');
      expect(pushRouteFor({'type': 'MISSION'}), '/today');
      expect(pushRouteFor({'type': 'REENGAGE'}), '/today');
      expect(pushRouteFor({}), '/today');
    });

    test('모르는 끼니면 끼니를 고르지 않고 식사 적기로', () {
      expect(pushRouteFor({'type': 'MEAL_CHECK', 'mealType': 'BRUNCH'}), '/write/meal');
    });
  });

  group('알림 설정', () {
    test('응답을 읽는다: 유형별 켜기 · 줄어든 알림', () {
      final s = NotificationSettings.fromJson({
        'items': [
          {'type': 'MEDICATION', 'enabled': true},
          {'type': 'FASTING', 'enabled': false},
        ],
        'reduced': [
          {'key': 'MEAL_CHECK:DINNER', 'type': 'MEAL_CHECK', 'mealType': 'DINNER', 'level': 'HALF'},
        ],
      });

      expect(s.items.map((i) => (i.type, i.enabled)), [('MEDICATION', true), ('FASTING', false)]);
      expect(s.items.map((i) => i.label), ['복약', '공복 측정']);
      expect(s.reduced.single.line, '저녁 끼니 확인 · 이틀에 한 번');
    });

    test('줄어든 단계 문구', () {
      ReducedAlarm r(String type, String? meal, String level) =>
          ReducedAlarm.fromJson({'key': type, 'type': type, 'mealType': meal, 'level': level});
      expect(r('FASTING', null, 'WEEKLY').line, '공복 측정 · 일주일에 한 번');
      expect(r('POST_MEAL', null, 'HALF').line, '식후 측정 · 이틀에 한 번');
    });
  });
}
