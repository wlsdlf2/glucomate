import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';
import 'package:material_ui/material_ui.dart';

import '../../core/theme/gm_colors.dart';
import '../../core/theme/gm_tokens.dart';
import '../../core/widgets/gm_button.dart';
import '../../core/widgets/gm_screen.dart';
import '../auth/auth_providers.dart';
import '../consent/consent_form.dart';
import '../consent/consent_manage_screen.dart';
import '../consent/consent_status.dart';
import '../dashboard/dashboard_screen.dart';
import '../medication/medication_schedule_screen.dart';
import '../notification/notification_settings_screen.dart';
import '../onboarding/profile_edit_screen.dart';
import '../reward/ledger_screen.dart';
import '../shop/room_screen.dart';
import '../theme/theme_controller.dart';
import '../theme/theme_screen.dart';
import 'withdraw_screen.dart';

/// S13 마이 · 설정. 지금은 기록 · 꾸미기 · 알림과 로그아웃 (다른 설정 항목은 각 기능을 만들 때)
class MyScreen extends ConsumerWidget {
  const MyScreen({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final c = context.colors;
    final theme = ref.watch(themeProvider);
    final health = ref.watch(consentStatusProvider).value?.of(ConsentType.sensitiveHealth);
    return GmScreen(
      key: const Key('screen-my'),
      title: '마이',
      child: ListView(
        children: [
          Text('기록', style: GmText.label.copyWith(color: c.inkSoft)),
          const SizedBox(height: GmSpace.s2),
          _Row(key: const Key('my-dashboard'), title: '주간 · 월간 요약', onTap: () => context.push(dashboardPath)),
          const SizedBox(height: GmSpace.s2),
          _Row(
            key: const Key('my-profile'),
            title: ProfilePart.profile.title,
            onTap: () => context.push(profileEditPath),
          ),
          const SizedBox(height: GmSpace.s2),
          _Row(
            key: const Key('my-routine'),
            title: ProfilePart.routine.title,
            onTap: () => context.push(routineEditPath),
          ),
          const SizedBox(height: GmSpace.s2),
          _Row(key: const Key('my-medication'), title: '복약 일정', onTap: () => context.push(medicationPath)),
          const SizedBox(height: GmSpace.s5),
          Text('꾸미기', style: GmText.label.copyWith(color: c.inkSoft)),
          const SizedBox(height: GmSpace.s2),
          _Row(key: const Key('my-theme'), title: '화면 테마', value: theme.label, onTap: () => context.push(themePath)),
          const SizedBox(height: GmSpace.s2),
          _Row(key: const Key('my-room'), title: '말랑이의 방', onTap: () => context.push(roomPath)),
          const SizedBox(height: GmSpace.s2),
          _Row(key: const Key('my-ledger'), title: '별사탕 내역', onTap: () => context.push(ledgerPath)),
          const SizedBox(height: GmSpace.s4),
          Text('알림', style: GmText.label.copyWith(color: c.inkSoft)),
          const SizedBox(height: GmSpace.s2),
          _Row(key: const Key('my-notifications'), title: '알림 설정', onTap: () => context.push(notificationSettingsPath)),
          const SizedBox(height: GmSpace.s5),
          Text('내 데이터', style: GmText.label.copyWith(color: c.inkSoft)),
          const SizedBox(height: GmSpace.s2),
          _Row(
            key: const Key('my-consents'),
            title: '동의 관리',
            value: health == null ? null : '건강정보 ${health.agreed ? '동의함' : '철회함'}',
            onTap: () => context.push(consentManagePath),
          ),
          const SizedBox(height: GmSpace.s2),
          _Row(key: const Key('my-withdraw'), title: '탈퇴', value: '기록 즉시 삭제', onTap: () => context.push(withdrawPath)),
          const SizedBox(height: GmSpace.s5),
          GmButton.secondary(
            key: const Key('sign-out'),
            label: '로그아웃',
            onPressed: () => ref.read(sessionProvider).signOut(),
          ),
        ],
      ),
    );
  }
}

class _Row extends StatelessWidget {
  const _Row({super.key, required this.title, this.value, required this.onTap});

  final String title;
  final String? value;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    final c = context.colors;
    return Material(
      color: c.surface,
      borderRadius: BorderRadius.circular(GmRadius.md),
      child: InkWell(
        borderRadius: BorderRadius.circular(GmRadius.md),
        onTap: onTap,
        child: ConstrainedBox(
          constraints: const BoxConstraints(minHeight: 56),
          child: Padding(
            padding: const EdgeInsets.symmetric(horizontal: GmSpace.s4),
            child: Row(
              children: [
                Expanded(
                  child: Text(title, style: GmText.bodyStrong.copyWith(color: c.ink)),
                ),
                if (value != null) Text(value!, style: GmText.body.copyWith(color: c.inkSoft)),
                const SizedBox(width: GmSpace.s1),
                Icon(Icons.chevron_right, color: c.inkSoft),
              ],
            ),
          ),
        ),
      ),
    );
  }
}
