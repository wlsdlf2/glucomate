import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';
import 'package:material_ui/material_ui.dart';

import '../../features/auth/auth_providers.dart';
import '../../features/comeback/comeback_screen.dart';
import '../../features/consent/consent_manage_screen.dart';
import '../../features/consent/consent_screen.dart';
import '../../features/dashboard/dashboard_screen.dart';
import '../../features/home/today_screen.dart';
import '../../features/insight/insight_detail_screen.dart';
import '../../features/insight/insight_screen.dart';
import '../../features/login/login_screen.dart';
import '../../features/medication/medication_schedule_screen.dart';
import '../../features/my/my_screen.dart';
import '../../features/notification/notification_settings_screen.dart';
import '../../features/onboarding/onboarding_screen.dart';
import '../../features/onboarding/profile_edit_screen.dart';
import '../../features/outbox/unsent_screen.dart';
import '../../features/records/records_screen.dart';
import '../../features/records/timeline.dart';
import '../../features/records/timeline_rows.dart';
import '../../features/records/write_routes.dart';
import '../../features/reward/ledger_screen.dart';
import '../../features/shop/room_screen.dart';
import '../../features/shop/shop_screen.dart';
import '../../features/splash/splash_screen.dart';
import '../../features/my/withdraw_screen.dart';
import '../../features/theme/theme_screen.dart';
import '../../features/write/exercise_write_screen.dart';
import '../../features/write/glucose_write_screen.dart';
import '../../features/write/meal_write_screen.dart';
import '../widgets/gm_bottom_nav.dart';
import '../../features/write/records_api.dart';
import '../../features/write/safety_notice_screen.dart';
import 'redirect.dart';

abstract final class Routes {
  static const splash = '/splash';
  static const login = '/login';
  static const consent = '/consent';
  static const onboarding = '/onboarding';
  static const today = '/today';
  static const records = '/records';
  static const insight = '/insight';
  static const insightDetailPattern = '/insights/:id';
  static String insightDetail(int id) => '/insights/$id';
  static const my = '/my';
}

final routerProvider = Provider<GoRouter>((ref) {
  final session = ref.watch(sessionProvider);
  final router = GoRouter(
    initialLocation: Routes.splash,
    refreshListenable: session,
    redirect: (context, state) => redirectFor(session.status, state.matchedLocation),
    routes: [
      GoRoute(path: Routes.splash, builder: (context, state) => const SplashScreen()),
      GoRoute(path: Routes.login, builder: (context, state) => const LoginScreen()),
      GoRoute(path: Routes.consent, builder: (context, state) => const ConsentScreen()),
      GoRoute(path: Routes.onboarding, builder: (context, state) => const OnboardingScreen()),
      GoRoute(path: unsentPath, builder: (context, state) => const UnsentScreen()),
      GoRoute(path: roomPath, builder: (context, state) => const RoomScreen()),
      GoRoute(path: ledgerPath, builder: (context, state) => const LedgerScreen()),
      GoRoute(
        path: comebackPath,
        builder: (context, state) =>
            ComebackScreen(lastRecordedOn: state.extra is DateTime ? state.extra! as DateTime : null),
      ),
      GoRoute(path: dashboardPath, builder: (context, state) => const DashboardScreen()),
      GoRoute(path: consentManagePath, builder: (context, state) => const ConsentManageScreen()),
      GoRoute(path: withdrawPath, builder: (context, state) => const WithdrawScreen()),
      GoRoute(path: themePath, builder: (context, state) => const ThemeScreen()),
      GoRoute(path: notificationSettingsPath, builder: (context, state) => const NotificationSettingsScreen()),
      GoRoute(
        path: profileEditPath,
        builder: (context, state) => const ProfileEditScreen(part: ProfilePart.profile),
      ),
      GoRoute(
        path: routineEditPath,
        builder: (context, state) => const ProfileEditScreen(part: ProfilePart.routine),
      ),
      GoRoute(path: medicationPath, builder: (context, state) => const MedicationScheduleScreen()),
      GoRoute(path: shopPath, builder: (context, state) => const ShopScreen()),
      GoRoute(
        path: Routes.insightDetailPattern,
        redirect: (context, state) => insightIdOf(state.pathParameters['id']) == null ? Routes.insight : null,
        builder: (context, state) => InsightDetailScreen(id: insightIdOf(state.pathParameters['id'])!),
      ),
      // 알림에서 낮은 수치를 적었을 때 보내는 안내 알림을 누르면
      GoRoute(
        path: '/safety/low',
        redirect: (context, state) => _lowSaved(state.uri) == null ? Routes.today : null,
        builder: (context, state) => SafetyNoticeScreen(
          notice: SafetyNotice.low,
          saved: _lowSaved(state.uri)!,
          onAgain: () => context.go(WriteRoutes.glucose),
          onDone: () => context.go(Routes.today),
        ),
      ),
      GoRoute(
        path: WriteRoutes.glucose,
        builder: (context, state) => GlucoseWriteScreen(
          // 알림에서 열면 측정 구분을 골라 둔다 (공복 · 식후)
          initialContext: switch (state.uri.queryParameters['context']) {
            final code? when code == GlucoseContext.fasting.code || code == GlucoseContext.afterMeal.code =>
              GlucoseContext.of(code),
            _ => null,
          },
          edit: state.extra is GlucoseRef ? state.extra! as GlucoseRef : null,
        ),
      ),
      GoRoute(
        path: WriteRoutes.meal,
        builder: (context, state) => MealWriteScreen(
          edit: state.extra is MealItem ? state.extra! as MealItem : null,
          // 끼니 확인 알림에서 열면 그 끼니를 골라 둔다
          initialMealType: MealType.values.where((m) => m.code == state.uri.queryParameters['mealType']).firstOrNull,
        ),
      ),
      GoRoute(
        path: WriteRoutes.exercise,
        builder: (context, state) =>
            ExerciseWriteScreen(edit: state.extra is ExerciseItem ? state.extra! as ExerciseItem : null),
      ),
      StatefulShellRoute.indexedStack(
        builder: (context, state, shell) => Scaffold(
          body: shell,
          bottomNavigationBar: GmBottomNav(
            key: const Key('bottom-nav'),
            currentIndex: shell.currentIndex,
            onTap: (i) => shell.goBranch(i, initialLocation: i == shell.currentIndex),
          ),
        ),
        branches: [
          _tab(Routes.today, const TodayScreen()),
          _tab(Routes.records, const RecordsScreen()),
          _tab(Routes.insight, const InsightScreen()),
          _tab(Routes.my, const MyScreen()),
        ],
      ),
    ],
  );
  ref.onDispose(router.dispose);
  return router;
});

StatefulShellBranch _tab(String path, Widget screen) => StatefulShellBranch(
  routes: [GoRoute(path: path, builder: (context, state) => screen)],
);

GlucoseSaved? _lowSaved(Uri uri) {
  final value = int.tryParse(uri.queryParameters['value'] ?? '');
  final at = DateTime.tryParse(uri.queryParameters['at'] ?? '');
  return value == null || at == null ? null : GlucoseSaved(valueMgDl: value, measuredAt: at.toUtc());
}

/// 인사이트 상세 경로의 ID (숫자가 아니면 null → 목록으로)
int? insightIdOf(String? raw) => raw == null ? null : int.tryParse(raw);
