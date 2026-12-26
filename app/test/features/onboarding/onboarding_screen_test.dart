import 'package:flutter_test/flutter_test.dart';
import 'package:glucomate/core/api/api_exception.dart';
import 'package:glucomate/features/onboarding/onboarding_screen.dart';
import 'package:glucomate/features/user/user_profile.dart';
import 'package:material_ui/material_ui.dart';
import 'package:mocktail/mocktail.dart';

import '../../support/screen_harness.dart';

final _profile = UserProfile.fromJson({
  'fastingTarget': {'min': 80, 'max': 130},
  'postMealTarget': {'min': 80, 'max': 180},
  'wakeTime': '07:00:00',
  'fastingTime': '07:30:00',
  'breakfastTime': '08:00:00',
  'lunchTime': '12:30:00',
  'dinnerTime': '19:00:00',
  'bedTime': '23:00:00',
  'measureFrequency': 'DAILY_1_2',
});

void main() {
  late MockUserApi api;
  late List<String> calls;

  setUp(() {
    api = MockUserApi();
    calls = [];
    when(() => api.profile()).thenAnswer((_) async => _profile);
    when(() => api.updateProfile(any())).thenAnswer((invocation) async {
      calls.add('profile');
      return _profile;
    });
    when(() => api.updateTheme(any())).thenAnswer((_) async => calls.add('theme'));
  });

  Future<void> pump(WidgetTester tester) => pumpScreen(
    tester,
    const OnboardingScreen(),
    userApi: api,
    overrides: [onboardingFinisherProvider.overrideWithValue(() async => calls.add('done'))],
  );

  Future<void> tap(WidgetTester tester, String key) async {
    await tester.ensureVisible(find.byKey(Key(key)));
    await tester.tap(find.byKey(Key(key)));
    await tester.pumpAndSettle();
  }

  Map<String, dynamic> lastProfile() =>
      verify(() => api.updateProfile(captureAny())).captured.last as Map<String, dynamic>;

  testWidgets('기본 정보: 당뇨 유형(선택)과 목표 범위를 보이고, 다음을 누르면 저장한다', (tester) async {
    await pump(tester);

    expect(find.text('2 / 6'), findsOneWidget);
    expect(find.text('말하지 않을래요'), findsOneWidget);
    expect(find.textContaining('의료진이 알려준 범위'), findsOneWidget);
    expect(find.textContaining('전단계이거나 임신 중이면 의료진에게 들은 범위를 적어 주세요'), findsOneWidget);
    await tap(tester, 'diabetes-TYPE2');
    await tap(tester, 'onboarding-next');

    expect(lastProfile(), {
      'diabetesType': 'TYPE2',
      'fastingTarget': {'min': 80, 'max': 130},
      'postMealTarget': {'min': 80, 'max': 180},
    });
    expect(find.text('3 / 6'), findsOneWidget);
  });

  testWidgets('생활 시간: 측정 빈도 · 안 먹는 끼니, 하루 1번 미만이면 주로 재는 쪽을 묻는다', (tester) async {
    await pump(tester);
    await tap(tester, 'onboarding-next');

    expect(find.byKey(const Key('primary-FASTING')), findsNothing);
    await tap(tester, 'frequency-LESS_THAN_DAILY');
    await tap(tester, 'primary-POST_MEAL');
    await tap(tester, 'skip-BREAKFAST');
    expect(find.text('안 먹음'), findsOneWidget);
    await tap(tester, 'onboarding-next');

    expect(lastProfile(), {
      'measureFrequency': 'LESS_THAN_DAILY',
      'primaryMeasure': 'POST_MEAL',
      'fastingTime': '07:30',
      'lunchTime': '12:30',
      'dinnerTime': '19:00',
      'skippedMeals': ['BREAKFAST'],
    });
    expect(find.text('4 / 6'), findsOneWidget);
  });

  testWidgets('약: 없다고 하면 복약 여부를 저장하고, 알림은 나중에 할 수 있고, 테마를 고르면 온보딩을 마친다', (tester) async {
    await pump(tester);
    await tap(tester, 'onboarding-next');
    await tap(tester, 'onboarding-next');

    expect(find.text('드시는 약이 있나요?'), findsOneWidget);
    await tap(tester, 'medication-no');
    expect(lastProfile(), {'usesMedication': false});

    expect(find.text('5 / 6'), findsOneWidget);
    expect(find.textContaining('수치는 넣지 않아요'), findsOneWidget);
    await tap(tester, 'notify-later');

    expect(find.text('6 / 6'), findsOneWidget);
    await tap(tester, 'theme-mint');
    await tap(tester, 'onboarding-start');

    verify(() => api.updateTheme('MINT')).called(1);
    expect(calls.last, 'done');
  });

  testWidgets('저장이 실패하면 다음 단계로 넘어가지 않는다', (tester) async {
    when(() => api.updateProfile(any())).thenThrow(Exception('offline'));
    await pump(tester);

    await tap(tester, 'onboarding-next');

    expect(find.text('2 / 6'), findsOneWidget);
  });

  testWidgets('뒤로 가면 방금 저장한 값을 보여 준다 (처음 값으로 되돌리지 않는다)', (tester) async {
    when(() => api.updateProfile(any())).thenAnswer(
      (_) async => UserProfile.fromJson({
        'fastingTarget': {'min': 90, 'max': 120},
        'postMealTarget': {'min': 80, 'max': 180},
        'measureFrequency': 'DAILY_1_2',
      }),
    );
    await pump(tester);
    await tester.enterText(find.byKey(const Key('fasting-min')), '90');
    await tester.enterText(find.byKey(const Key('fasting-max')), '120');
    await tap(tester, 'onboarding-next');

    await tap(tester, 'onboarding-back');
    await tap(tester, 'onboarding-next');

    expect(lastProfile()['fastingTarget'], {'min': 90, 'max': 120});
  });

  testWidgets('정보를 불러오지 못하면 다시 시도할 수 있다', (tester) async {
    when(() => api.profile()).thenAnswer((_) async => throw const NetworkException());
    await pump(tester);
    expect(find.text('정보를 불러오지 못했어요'), findsOneWidget);

    when(() => api.profile()).thenAnswer((_) async => _profile);
    await tap(tester, 'profile-retry');

    expect(find.byKey(const Key('onboarding-next')), findsOneWidget);
  });

  testWidgets('약 이름을 어디에 두는지, 끼니 시각을 저절로 맞추는지 사실과 다르게 말하지 않는다', (tester) async {
    await pump(tester);
    await tap(tester, 'onboarding-next');
    expect(find.textContaining('실제 시간으로 맞춰져요', skipOffstage: false), findsNothing);
    await tap(tester, 'onboarding-next');

    expect(find.textContaining('기기에만'), findsNothing);
    expect(find.textContaining('약 이름은 알림에 나오지 않아요'), findsOneWidget);
  });

  Future<void> toTheme(WidgetTester tester) async {
    await pump(tester);
    await tap(tester, 'onboarding-next');
    await tap(tester, 'onboarding-next');
    await tap(tester, 'medication-no');
    await tap(tester, 'notify-later');
    expect(find.text('6 / 6'), findsOneWidget);
  }

  testWidgets('테마 단계에서 뒤로 오면 다시 불러오지 않고 저장한 값으로 보여 준다', (tester) async {
    await toTheme(tester);
    when(() => api.profile()).thenAnswer((_) async => throw const NetworkException());

    await tap(tester, 'onboarding-back');

    expect(find.text('5 / 6'), findsOneWidget);
    expect(find.text('정보를 불러오지 못했어요'), findsNothing);
  });

  testWidgets('기기 뒤로가기도 앞 단계로 간다 (앱이 꺼지지 않는다)', (tester) async {
    await toTheme(tester);

    await tester.binding.handlePopRoute();
    await tester.pumpAndSettle();
    expect(find.text('5 / 6'), findsOneWidget);

    await tester.binding.handlePopRoute();
    await tester.pumpAndSettle();
    expect(find.text('4 / 6'), findsOneWidget);
  });

  testWidgets('테마 저장에서 예상 밖 오류가 나도 안내하고 그 단계에 머문다', (tester) async {
    when(() => api.updateTheme(any())).thenThrow(Exception('unexpected'));
    await toTheme(tester);

    await tap(tester, 'theme-mint');
    await tap(tester, 'onboarding-start');

    expect(find.textContaining('저장하지 못했어요'), findsOneWidget);
    expect(find.text('6 / 6'), findsOneWidget);
    expect(calls, isNot(contains('done')));
  });

  testWidgets('목표 범위가 비었거나 최소가 최대보다 작지 않으면 저장하지 않고 안내한다', (tester) async {
    await pump(tester);

    await tester.enterText(find.byKey(const Key('fasting-min')), '');
    await tap(tester, 'onboarding-next');
    expect(find.textContaining('목표 범위를'), findsOneWidget);

    await tester.enterText(find.byKey(const Key('fasting-min')), '130');
    await tap(tester, 'onboarding-next');
    expect(find.textContaining('목표 범위를'), findsOneWidget);
    verifyNever(() => api.updateProfile(any()));

    await tester.enterText(find.byKey(const Key('fasting-min')), '90');
    await tap(tester, 'onboarding-next');
    expect(find.text('3 / 6'), findsOneWidget);
  });
}
