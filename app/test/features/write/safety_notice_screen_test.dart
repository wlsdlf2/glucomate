import 'package:flutter_test/flutter_test.dart';
import 'package:glucomate/features/write/records_api.dart';
import 'package:glucomate/features/write/safety_notice_screen.dart';
import 'package:material_ui/material_ui.dart';

import '../../support/screen_harness.dart';

void main() {
  Future<void> pumpNotice(WidgetTester tester, SafetyNotice notice, int value) async {
    await pumpScreen(
      tester,
      SafetyNoticeScreen(
        notice: notice,
        saved: GlucoseSaved(valueMgDl: value, measuredAt: DateTime.utc(2026, 12, 16, 6)),
        onAgain: () {},
        onDone: () {},
      ),
    );
  }

  Future<void> expectText(WidgetTester tester, String text) async {
    await tester.scrollUntilVisible(find.textContaining(text), 100);
    expect(find.textContaining(text), findsOneWidget, reason: text);
  }

  testWidgets('낮은 수치 안내는 들은 방법이 없을 때 할 일과 다시 잴 때를 알려 준다', (tester) async {
    await pumpNotice(tester, SafetyNotice.low, 62);

    await expectText(tester, '들은 방법이 없고 삼킬 수 있다면, 당분 15g(예: 주스 반 컵, 120mL)');
    await expectText(tester, '15분 뒤 다시 재고, 여전히 70 미만이면 한 번 더');
  });

  testWidgets('낮은 수치 안내는 스스로 먹기 어려우면 119에 연락하고 음식을 먹이지 말라고 알려 준다', (tester) async {
    await pumpNotice(tester, SafetyNotice.low, 62);

    await expectText(tester, '의식이 흐리거나 스스로 먹기 어려우면 바로 119');
    await expectText(tester, '주변 사람은 음식이나 음료를 먹이지 마세요');
  });

  testWidgets('매우 높은 수치 안내는 수치가 아니라 증상이 있을 때 119에 연락하라고 알려 주고 전화 버튼을 둔다', (tester) async {
    await pumpNotice(tester, SafetyNotice.veryHigh, 320);

    expect(find.text('119에 전화하기'), findsOneWidget);
    await expectText(tester, '의식이 흐려지거나, 토하기를 반복하거나, 숨쉬기 힘들면 바로 119');
  });

  for (final (value, emergencyFirst) in [(53, true), (54, false)]) {
    testWidgets('낮은 수치 $value: 54 미만이면 119 안내를 맨 위에 둔다', (tester) async {
      await pumpNotice(tester, SafetyNotice.low, value);

      final first = emergencyFirst ? '의식이 흐리거나 스스로 먹기 어려우면' : '의료진에게 들은 저혈당 대처 방법';
      final firstRow = find.ancestor(of: find.textContaining(first), matching: find.byType(Row)).first;
      expect(find.descendant(of: firstRow, matching: find.text('1')), findsOneWidget);
    });
  }
}
