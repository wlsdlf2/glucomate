import 'dart:async';

import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_riverpod/misc.dart' show Override;
import 'package:flutter_test/flutter_test.dart';
import 'package:glucomate/core/api/api_exception.dart';
import 'package:glucomate/core/clock.dart';
import 'package:glucomate/core/connectivity.dart';
import 'package:glucomate/core/theme/app_theme.dart';
import 'package:glucomate/core/theme/gm_colors.dart';
import 'package:glucomate/features/comeback/comeback.dart';
import 'package:glucomate/features/comeback/comeback_api.dart';
import 'package:glucomate/features/insight/insight_api.dart';
import 'package:glucomate/features/medication/medication.dart';
import 'package:glucomate/features/medication/medication_api.dart';
import 'package:glucomate/features/mission/mission_api.dart';
import 'package:glucomate/features/notification/notification.dart';
import 'package:glucomate/features/notification/notification_api.dart';
import 'package:glucomate/features/outbox/outbox_providers.dart';
import 'package:glucomate/features/outbox/outbox_sender.dart';
import 'package:glucomate/features/records/timeline_api.dart';
import 'package:glucomate/features/reward/wallet.dart';
import 'package:glucomate/features/reward/wallet_api.dart';
import 'package:glucomate/features/shop/room.dart';
import 'package:glucomate/features/shop/shop_api.dart';
import 'package:glucomate/features/write/records_api.dart';
import 'package:material_ui/material_ui.dart';
import 'package:glucomate/features/auth/auth_providers.dart';
import 'package:glucomate/features/user/user_api.dart';
import 'package:mocktail/mocktail.dart';

import 'memory_outbox_store.dart';

class MockTimelineApi extends Mock implements TimelineApi {}

class MockRecordsApi extends Mock implements RecordsApi {}

class MockWalletApi extends Mock implements WalletApi {}

class MockShopApi extends Mock implements ShopApi {}

class MockComebackApi extends Mock implements ComebackApi {}

/// 복귀 환영을 쓰지 않는 화면 테스트: 보일 것 없음
class _NoComebackApi extends Mock implements ComebackApi {
  _NoComebackApi() {
    when(get).thenAnswer((_) async => const Comeback(due: false, lastRecordedOn: null));
  }
}

class MockUserApi extends Mock implements UserApi {}

/// 상점 · 방을 쓰지 않는 화면 테스트: 빈 방
class _EmptyShopApi extends Mock implements ShopApi {
  _EmptyShopApi() {
    when(room).thenAnswer((_) async => RoomState.empty);
    when(items).thenAnswer((_) async => []);
  }
}

/// 별사탕을 쓰지 않는 화면 테스트: 잔액 10, 지급 없음 (늘 같은 지갑이라 저장 뒤 안내도 없음)
class _QuietWalletApi extends Mock implements WalletApi {
  _QuietWalletApi() {
    when(wallet).thenAnswer((_) async => const Wallet(balance: 10, earnedToday: 0, dailyCap: 15, recent: []));
  }
}

/// 실험을 쓰지 않는 화면 테스트: 제안 · 진행 중 없음
class _EmptyMissionApi extends Mock implements MissionApi {
  _EmptyMissionApi() {
    when(list).thenAnswer((_) async => []);
  }
}

class MockNotificationApi extends Mock implements NotificationApi {}

/// 알림 설정을 쓰지 않는 화면 테스트는 모두 켜진 기본값
class _DefaultNotificationApi extends Mock implements NotificationApi {
  _DefaultNotificationApi() {
    when(settings).thenAnswer((_) async => NotificationSettings.fromJson({'items': [], 'reduced': []}));
  }
}

/// 복약을 쓰지 않는 화면 테스트: 일정 없음
class _EmptyMedicationApi extends Mock implements MedicationApi {
  _EmptyMedicationApi() {
    when(schedules).thenAnswer((_) async => []);
    when(day).thenAnswer((_) async => MedicationDay(date: DateTime(2026, 12, 16), items: const []));
  }
}

class _EmptyInsightApi extends Mock implements InsightApi {
  _EmptyInsightApi() {
    when(list).thenAnswer((_) async => []);
    when(progress).thenAnswer((_) async => []);
  }
}

/// 메모리 저장소를 쓰는 큐. 보내면 늘 연결 오류 (화면 테스트는 가짜 RecordsApi로 저장하므로 쓰이지 않음)
OutboxSender memoryOutbox({MemoryOutboxStore? store}) => OutboxSender(
  store: store ?? MemoryOutboxStore(),
  clock: () => testNow.toUtc(),
  currentUserId: () async => 7,
  post: (kind, body) async => throw const NetworkException(),
  // 다시 시도 예약은 하지 않는다 (테스트가 끝난 뒤 남는 타이머가 없게)
  schedule: (delay, callback) => Timer(Duration.zero, () {})..cancel(),
);

/// 서울 2026-12-16(수) 15:00
final testNow = DateTime(2026, 12, 16, 15);

/// 서울 시각으로 보여 준다 (UTC + 9). 기기 타임존과 상관없이 같은 결과가 나오게
DateTime toSeoul(DateTime utc) => utc.toUtc().add(const Duration(hours: 9));

/// 화면 하나를 테마 · 가짜 API · 고정 시각으로 띄운다. 보이는 시각은 서울 기준([toSeoul]),
/// 저장되는 시각까지 볼 때는 앱과 같은 기기 시각 변환(`toLocal: (utc) => utc.toLocal()`)을 넘긴다
/// [pushed]면 빈 첫 화면 위에 열어 '닫힘'을 확인할 수 있게 한다
Future<void> pumpScreen(
  WidgetTester tester,
  Widget screen, {
  TimelineApi? timelineApi,
  RecordsApi? recordsApi,
  InsightApi? insightApi,
  MedicationApi? medicationApi,
  MissionApi? missionApi,
  NotificationApi? notificationApi,
  WalletApi? walletApi,
  ShopApi? shopApi,
  UserApi? userApi,
  ComebackApi? comebackApi,
  OutboxSender? outbox,
  DateTime? now,
  DateTime Function()? clock,
  DateTime Function(DateTime utc)? toLocal,
  bool pushed = false,
  List<Override> overrides = const [],
}) async {
  await tester.pumpWidget(
    ProviderScope(
      overrides: [
        timelineApiProvider.overrideWithValue(timelineApi ?? MockTimelineApi()),
        recordsApiProvider.overrideWithValue(recordsApi ?? MockRecordsApi()),
        // 인사이트를 쓰지 않는 화면 테스트는 빈 목록 · 빈 진행도
        insightApiProvider.overrideWithValue(insightApi ?? _EmptyInsightApi()),
        missionApiProvider.overrideWithValue(missionApi ?? _EmptyMissionApi()),
        notificationApiProvider.overrideWithValue(notificationApi ?? _DefaultNotificationApi()),
        medicationApiProvider.overrideWithValue(medicationApi ?? _EmptyMedicationApi()),
        walletApiProvider.overrideWithValue(walletApi ?? _QuietWalletApi()),
        shopApiProvider.overrideWithValue(shopApi ?? _EmptyShopApi()),
        comebackApiProvider.overrideWithValue(comebackApi ?? _NoComebackApi()),
        connectivityChangesProvider.overrideWithValue(const Stream.empty()),
        userApiProvider.overrideWithValue(userApi ?? MockUserApi()),
        // 저장 뒤 지갑을 다시 볼 때 기다리지 않는다 (테스트가 끝난 뒤 남는 타이머가 없게)
        rewardSleepProvider.overrideWithValue((delay) async {}),
        // 기기 DB 대신 메모리 큐 (보내기는 하지 않음)
        outboxSenderProvider.overrideWithValue(outbox ?? memoryOutbox()),
        clockProvider.overrideWithValue(clock ?? () => now ?? testNow),
        localTimeProvider.overrideWithValue(toLocal ?? toSeoul),
        ...overrides,
      ],
      child: MaterialApp(
        theme: buildAppTheme(GmThemeId.defaultTheme),
        home: pushed ? _Opener(screen: screen) : Scaffold(body: screen),
      ),
    ),
  );
  await tester.pumpAndSettle();
  if (pushed) {
    await tester.tap(find.byKey(const Key('open')));
    await tester.pumpAndSettle();
  }
}

/// 첫 화면: [screen]을 위에 연다
class _Opener extends StatelessWidget {
  const _Opener({required this.screen});

  final Widget screen;

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      key: const Key('opener'),
      body: Center(
        child: TextButton(
          key: const Key('open'),
          onPressed: () => Navigator.of(context).push(MaterialPageRoute<void>(builder: (_) => screen)),
          child: const Text('열기'),
        ),
      ),
    );
  }
}
