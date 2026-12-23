import 'package:flutter_test/flutter_test.dart';
import 'package:glucomate/features/onboarding/profile_edit_screen.dart';
import 'package:glucomate/features/user/user_profile.dart';
import 'package:mocktail/mocktail.dart';
import 'package:material_ui/material_ui.dart';

import '../../support/screen_harness.dart';

/// 새 사용자의 서버 응답: 식후 목표는 최댓값만 있다
Map<String, dynamic> _newUser() => {
  'fastingTarget': {'min': 80, 'max': 130},
  'postMealTarget': {'min': null, 'max': 180},
  'breakfastTime': '08:00:00',
  'lunchTime': '12:30:00',
  'dinnerTime': '19:00:00',
  'measureFrequency': 'DAILY_1_2',
};

void main() {
  test('식후 목표의 최솟값이 없는 프로필을 읽는다', () {
    final profile = UserProfile.fromJson(_newUser());

    expect(profile.postMealMin, isNull);
    expect(profile.postMealMax, 180);
  });

  testWidgets('기본 정보: 식후 최솟값이 없어도 저장하고, 없는 그대로 보낸다', (tester) async {
    final api = MockUserApi();
    final profile = UserProfile.fromJson(_newUser());
    when(() => api.profile()).thenAnswer((_) async => profile);
    when(() => api.updateProfile(any())).thenAnswer((_) async => profile);

    await pumpScreen(tester, const ProfileEditScreen(part: ProfilePart.profile), userApi: api, pushed: true);
    await tester.tap(find.byKey(const Key('onboarding-next')));
    await tester.pumpAndSettle();

    final change = verify(() => api.updateProfile(captureAny())).captured.single as Map<String, dynamic>;
    expect(change['postMealTarget'], {'min': null, 'max': 180});
  });
}
