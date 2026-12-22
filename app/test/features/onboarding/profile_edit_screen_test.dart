import 'package:flutter_test/flutter_test.dart';
import 'package:glucomate/features/onboarding/profile_edit_screen.dart';
import 'package:glucomate/features/user/user_profile.dart';
import 'package:material_ui/material_ui.dart';
import 'package:mocktail/mocktail.dart';

import '../../support/screen_harness.dart';

final _profile = UserProfile.fromJson({
  'fastingTarget': {'min': 80, 'max': 130},
  'postMealTarget': {'min': 80, 'max': 180},
  'breakfastTime': null,
  'lunchTime': '12:30:00',
  'dinnerTime': '19:00:00',
  'measureFrequency': 'DAILY_3_PLUS',
});

void main() {
  late MockUserApi api;

  setUp(() {
    api = MockUserApi();
    when(() => api.profile()).thenAnswer((_) async => _profile);
    when(() => api.updateProfile(any())).thenAnswer((_) async => _profile);
  });

  testWidgets('생활 시간: 지금 값(안 먹는 끼니 포함)을 보여 주고, 저장하면 서버에 바꾸고 닫힌다', (tester) async {
    await pumpScreen(tester, const ProfileEditScreen(part: ProfilePart.routine), userApi: api, pushed: true);

    expect(find.text('안 먹음'), findsOneWidget);
    await tester.tap(find.byKey(const Key('skip-BREAKFAST')));
    await tester.pumpAndSettle();
    await tester.tap(find.byKey(const Key('onboarding-next')));
    await tester.pumpAndSettle();

    final change = verify(() => api.updateProfile(captureAny())).captured.single as Map<String, dynamic>;
    expect(change['breakfastTime'], '08:00');
    expect(change['skippedMeals'], isEmpty);
    expect(find.byKey(const Key('opener')), findsOneWidget);
  });

  testWidgets('기본 정보: 저장 버튼은 "저장"', (tester) async {
    await pumpScreen(tester, const ProfileEditScreen(part: ProfilePart.profile), userApi: api, pushed: true);

    expect(find.text('저장'), findsOneWidget);
    expect(find.text('말하지 않을래요'), findsOneWidget);
  });
}
