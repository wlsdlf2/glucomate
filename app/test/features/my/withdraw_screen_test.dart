import 'package:flutter_test/flutter_test.dart';
import 'package:glucomate/core/api/api_exception.dart';
import 'package:glucomate/core/widgets/gm_button.dart';
import 'package:glucomate/features/my/withdraw_screen.dart';
import 'package:material_ui/material_ui.dart';
import 'package:mocktail/mocktail.dart';

import '../../support/screen_harness.dart';

void main() {
  late MockUserApi api;

  setUp(() => api = MockUserApi());

  GmButton submit(WidgetTester tester) => tester.widget<GmButton>(find.byKey(const Key('withdraw-submit')));

  testWidgets('지워지는 것과 되돌릴 수 없음을 알리고, 확인을 체크해야 탈퇴할 수 있다', (tester) async {
    await pumpScreen(tester, const WithdrawScreen(), userApi: api);

    expect(find.text('지운 기록은 되돌릴 수 없어요.'), findsOneWidget);
    expect(submit(tester).onPressed, isNull);

    await tester.tap(find.byKey(const Key('withdraw-confirm')));
    await tester.pumpAndSettle();

    expect(submit(tester).onPressed, isNotNull);
    verifyNever(() => api.withdraw());
  });

  testWidgets('탈퇴가 실패하면 화면에 남아 안내하고 다시 누를 수 있다', (tester) async {
    when(() => api.withdraw()).thenThrow(const NetworkException());
    await pumpScreen(tester, const WithdrawScreen(), userApi: api);

    await tester.tap(find.byKey(const Key('withdraw-confirm')));
    await tester.pumpAndSettle();
    await tester.tap(find.byKey(const Key('withdraw-submit')));
    await tester.pumpAndSettle();

    expect(find.text(const NetworkException().message), findsOneWidget);
    expect(submit(tester).onPressed, isNotNull);
  });
}
