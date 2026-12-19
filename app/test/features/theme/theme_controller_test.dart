import 'dart:async';

import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:glucomate/core/api/api_exception.dart';
import 'package:glucomate/core/theme/gm_colors.dart';
import 'package:glucomate/features/auth/auth_providers.dart';
import 'package:glucomate/features/theme/theme_controller.dart';
import 'package:mocktail/mocktail.dart';

import '../../support/screen_harness.dart';

void main() {
  late MockUserApi api;
  late ProviderContainer container;

  setUp(() {
    api = MockUserApi();
    container = ProviderContainer(overrides: [userApiProvider.overrideWithValue(api)]);
    addTearDown(container.dispose);
  });

  ThemeController controller() => container.read(themeProvider.notifier);
  GmThemeId current() => container.read(themeProvider);

  group('서버 이름', () {
    test('서버 값(대문자)을 테마로 읽는다', () {
      expect(GmThemeIdServer.fromServer('PEACH'), GmThemeId.peach);
      expect(GmThemeIdServer.fromServer('LEMON'), GmThemeId.lemon);
    });

    test('모르는 값이면 하늘', () {
      expect(GmThemeIdServer.fromServer('PINK'), GmThemeId.sky);
      expect(GmThemeIdServer.fromServer(null), GmThemeId.sky);
    });

    test('서버에는 대문자 이름으로 보낸다', () {
      expect(GmThemeId.lavender.serverName, 'LAVENDER');
    });
  });

  test('처음은 하늘', () {
    expect(current(), GmThemeId.sky);
  });

  test('불러오면 프로필의 테마가 된다', () async {
    when(api.theme).thenAnswer((_) async => 'MINT');

    await controller().load();

    expect(current(), GmThemeId.mint);
  });

  test('불러오기가 실패하면 지금 테마를 그대로 둔다 (오프라인에서도 앱이 열린다)', () async {
    when(api.theme).thenThrow(const NetworkException());

    await controller().load();

    expect(current(), GmThemeId.sky);
  });

  test('고르면 서버에 저장한 뒤 테마가 바뀐다', () async {
    when(() => api.updateTheme(any())).thenAnswer((_) async {});

    await controller().choose(GmThemeId.peach);

    verify(() => api.updateTheme('PEACH')).called(1);
    expect(current(), GmThemeId.peach);
  });

  test('저장이 실패하면 테마는 그대로이고 실패를 알린다', () async {
    when(() => api.updateTheme(any())).thenThrow(const NetworkException());

    await expectLater(controller().choose(GmThemeId.peach), throwsA(isA<NetworkException>()));

    expect(current(), GmThemeId.sky);
  });

  test('불러오는 중에 로그아웃하면 늦게 온 응답을 버린다 (이전 사용자의 테마가 남지 않게)', () async {
    final response = Completer<String?>();
    when(api.theme).thenAnswer((_) => response.future);

    final loading = controller().load();
    controller().reset();
    response.complete('LEMON');
    await loading;

    expect(current(), GmThemeId.sky);
  });

  test('로그아웃하면 하늘로 돌아간다', () async {
    when(api.theme).thenAnswer((_) async => 'LEMON');
    await controller().load();

    controller().reset();

    expect(current(), GmThemeId.sky);
  });
}
