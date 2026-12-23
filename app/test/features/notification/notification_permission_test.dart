import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:glucomate/features/notification/push.dart';
import 'package:glucomate/features/onboarding/onboarding_screen.dart';
import 'package:mocktail/mocktail.dart';

class _MockSource extends Mock implements PushSource {}

void main() {
  late _MockSource source;
  late ProviderContainer container;

  setUp(() {
    source = _MockSource();
    container = ProviderContainer(overrides: [pushSourceProvider.overrideWithValue(source)]);
    addTearDown(container.dispose);
  });

  test('온보딩 알림 단계에서 허용을 고르면 알림 권한을 묻는다', () async {
    when(() => source.requestPermission()).thenAnswer((_) async {});

    await container.read(notificationPermissionProvider)();

    verify(() => source.requestPermission()).called(1);
  });

  test('권한 요청이 실패해도 온보딩을 막지 않는다', () async {
    when(() => source.requestPermission()).thenThrow(Exception('platform'));

    await expectLater(container.read(notificationPermissionProvider)(), completes);
  });

  test('나중에 할게요를 고르면 권한 묻기를 미룬다', () {
    when(() => source.postponePermission()).thenReturn(null);

    container.read(notificationPostponeProvider)();

    verify(() => source.postponePermission()).called(1);
    verifyNever(() => source.requestPermission());
  });
}
