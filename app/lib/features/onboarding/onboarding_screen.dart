import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';
import 'package:material_ui/material_ui.dart';

import '../../core/api/api_exception.dart';
import '../../core/theme/gm_colors.dart';
import '../../core/theme/gm_tokens.dart';
import '../../core/widgets/gm_button.dart';
import '../../core/widgets/gm_choice_chip.dart';
import '../auth/auth_providers.dart';
import '../medication/medication_schedule_screen.dart';
import '../notification/push.dart';
import '../theme/theme_screen.dart';
import '../user/user_profile.dart';
import 'profile_loader.dart';
import 'profile_step.dart';
import 'routine_step.dart';

/// 온보딩을 마친다 (테스트에서 바꿔 끼움)
final onboardingFinisherProvider = Provider<Future<void> Function()>(
  (ref) =>
      () => ref.read(sessionProvider).completeOnboarding(),
);

/// 알림 권한을 묻는다. 실패해도 온보딩은 이어 간다
final notificationPermissionProvider = Provider<Future<void> Function()>(
  (ref) => () async {
    try {
      await ref.read(pushSourceProvider).requestPermission();
    } catch (_) {
      // 권한은 기기 설정에서 다시 켤 수 있다
    }
  },
);

/// 알림을 '나중에' 정하기로 함. 온보딩을 마치며 토큰을 등록할 때 바로 다시 묻지 않게
final notificationPostponeProvider = Provider<void Function()>(
  (ref) =>
      () => ref.read(pushSourceProvider).postponePermission(),
);

/// 남은 온보딩 2/6 ~ 6/6 (디자인 Ob4 ~ Ob8). 1/6은 소개 · 로그인 · 동의
class OnboardingScreen extends ConsumerStatefulWidget {
  const OnboardingScreen({super.key});

  @override
  ConsumerState<OnboardingScreen> createState() => _OnboardingScreenState();
}

class _OnboardingScreenState extends ConsumerState<OnboardingScreen> {
  /// 0 기본 정보 · 1 생활 시간 · 2 약 · 3 알림 · 4 테마
  int _step = 0;
  bool _busy = false;

  /// 마지막으로 저장한 프로필. 뒤로 가도 저장한 값을 보여 준다
  UserProfile? _saved;

  void _back() => setState(() => _step--);

  void _next() => setState(() => _step++);

  /// 프로필을 저장하고 다음 단계로. 실패하면 이 단계에 머문다
  Future<void> _save(Map<String, dynamic> change) async {
    setState(() => _busy = true);
    try {
      _saved = await ref.read(userApiProvider).updateProfile(change);
      if (mounted) _next();
    } on ApiException catch (e) {
      _error(e.message);
    } catch (_) {
      _error('저장하지 못했어요. 잠시 뒤 다시 해 주세요');
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  void _error(String message) {
    if (mounted) ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(message)));
  }

  Future<void> _medication(bool uses) async {
    await _save({'usesMedication': uses});
    // 약이 있으면 복약 일정을 바로 넣게 한다 (나중에 마이에서도 할 수 있음)
    if (uses && mounted && _step == 3) await context.push(medicationPath);
  }

  void _later() {
    ref.read(notificationPostponeProvider)();
    _next();
  }

  Future<void> _notify() async {
    await ref.read(notificationPermissionProvider)();
    if (mounted) _next();
  }

  @override
  Widget build(BuildContext context) => PopScope(
    // 기기 뒤로가기도 앞 단계로 (첫 단계에서는 앱을 나감)
    canPop: _step == 0,
    onPopInvokedWithResult: (didPop, _) {
      if (!didPop && !_busy) _back();
    },
    child: _buildStep(context),
  );

  Widget _buildStep(BuildContext context) {
    if (_step == 4) {
      return ThemeScreen(onboarding: true, onBack: _back, onStart: ref.read(onboardingFinisherProvider));
    }
    final c = context.colors;
    return Scaffold(
      key: const Key('screen-onboarding'),
      backgroundColor: c.bg,
      body: SafeArea(
        child: Padding(
          padding: const EdgeInsets.symmetric(horizontal: GmSpace.s5),
          child: ProfileLoader(
            known: _saved,
            builder: (profile) {
              return Column(
                crossAxisAlignment: CrossAxisAlignment.stretch,
                children: [
                  OnboardingHeader(step: _step + 2, title: _titles[_step], onBack: _step == 0 ? null : _back),
                  Expanded(
                    child: switch (_step) {
                      0 => ProfileStep(profile: profile, busy: _busy, onSubmit: _save),
                      1 => RoutineStep(profile: profile, busy: _busy, onSubmit: _save),
                      2 => _MedicationStep(busy: _busy, onAnswer: _medication),
                      _ => _NotifyStep(onEnable: _notify, onLater: _later),
                    },
                  ),
                ],
              );
            },
          ),
        ),
      ),
    );
  }

  static const _titles = ['기본 정보', '측정 빈도 · 생활 시간', '복약', '알림 권한'];
}

/// 단계 머리: 뒤로 · 제목 · 'n / 6'
class OnboardingHeader extends StatelessWidget {
  const OnboardingHeader({super.key, required this.step, required this.title, this.onBack});

  final int step;
  final String title;
  final VoidCallback? onBack;

  @override
  Widget build(BuildContext context) {
    final c = context.colors;
    return SizedBox(
      height: 56,
      child: Row(
        children: [
          if (onBack != null)
            IconButton(
              key: const Key('onboarding-back'),
              tooltip: '뒤로',
              onPressed: onBack,
              icon: Icon(Icons.chevron_left, color: c.ink),
            ),
          Expanded(
            child: Text(title, style: GmText.cardTitle.copyWith(color: c.ink)),
          ),
          Text('$step / 6', style: GmText.label.copyWith(color: c.inkSoft)),
        ],
      ),
    );
  }
}

class _MedicationStep extends StatelessWidget {
  const _MedicationStep({required this.busy, required this.onAnswer});

  final bool busy;
  final ValueChanged<bool> onAnswer;

  @override
  Widget build(BuildContext context) {
    final c = context.colors;
    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        const SizedBox(height: GmSpace.s4),
        Text('드시는 약이 있나요?', style: GmText.titleXl.copyWith(color: c.ink)),
        const SizedBox(height: GmSpace.s2),
        Text(
          '있으면 챙길 때를 알려 드리고, 홈에서 먹었는지 체크할 수 있어요. 약 이름은 알림에 나오지 않아요.',
          style: GmText.bodySm.copyWith(color: c.inkSoft),
        ),
        const Spacer(),
        GmButton(key: const Key('medication-yes'), label: '네, 있어요', onPressed: busy ? null : () => onAnswer(true)),
        const SizedBox(height: GmSpace.s2),
        GmButton.secondary(
          key: const Key('medication-no'),
          label: '없어요',
          onPressed: busy ? null : () => onAnswer(false),
        ),
        const SizedBox(height: GmSpace.s4),
      ],
    );
  }
}

class _NotifyStep extends StatelessWidget {
  const _NotifyStep({required this.onEnable, required this.onLater});

  final VoidCallback onEnable;
  final VoidCallback onLater;

  @override
  Widget build(BuildContext context) {
    final c = context.colors;
    Widget row(String title, String detail) => Padding(
      padding: const EdgeInsets.symmetric(vertical: GmSpace.s2),
      child: Row(
        children: [
          Expanded(
            child: Text(title, style: GmText.bodyStrong.copyWith(color: c.ink)),
          ),
          Text(detail, style: GmText.bodySm.copyWith(color: c.inkSoft)),
        ],
      ),
    );
    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        Expanded(
          child: ListView(
            children: [
              const SizedBox(height: GmSpace.s4),
              Text('잊지 않게,\n필요한 때만 알려드릴게요', style: GmText.titleXl.copyWith(color: c.ink)),
              const SizedBox(height: GmSpace.s4),
              row('공복 측정', '아침 공복 시간에'),
              row('복약', '챙길 때'),
              row('끼니 확인', '기록이 없을 때만'),
              row('식후 측정', '식사 기록 뒤'),
              const SizedBox(height: GmSpace.s3),
              Text(
                '질환명 · 약 이름 · 수치는 넣지 않아요. 하루에 보내는 수는 정해져 있고, 답이 없는 알림은 저절로 줄어들어요.',
                style: GmText.bodySm.copyWith(color: c.inkSoft),
              ),
            ],
          ),
        ),
        GmButton(key: const Key('notify-enable'), label: '알림 켜고 계속', onPressed: onEnable),
        const SizedBox(height: GmSpace.s2),
        GmButton.secondary(key: const Key('notify-later'), label: '나중에 할게요', onPressed: onLater),
        const SizedBox(height: GmSpace.s4),
      ],
    );
  }
}

/// 칩 여러 개 (한 줄에 넘치면 다음 줄)
class ChoiceChips extends StatelessWidget {
  const ChoiceChips({
    super.key,
    required this.keyPrefix,
    required this.labels,
    required this.selected,
    required this.onSelect,
  });

  final String keyPrefix;
  final Map<String, String> labels;
  final String? selected;
  final ValueChanged<String> onSelect;

  @override
  Widget build(BuildContext context) => Wrap(
    spacing: GmSpace.s2,
    runSpacing: GmSpace.s2,
    children: [
      for (final MapEntry(:key, :value) in labels.entries)
        GmChoiceChip(key: Key('$keyPrefix-$key'), label: value, selected: key == selected, onTap: () => onSelect(key)),
    ],
  );
}
