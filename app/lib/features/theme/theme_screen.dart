import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';

import '../../core/api/api_exception.dart';
import '../../core/theme/app_theme.dart';
import '../../core/theme/gm_colors.dart';
import '../../core/theme/gm_tokens.dart';
import '../../core/widgets/gm_button.dart';
import 'theme_controller.dart';

/// 화면 테마 경로
const themePath = '/theme';

/// S18 화면 테마 (디자인 Ob8-Theme). 고르는 동안 이 화면이 그 색으로 바뀌고, 저장해야 앱 전체가 바뀐다
class ThemeScreen extends ConsumerStatefulWidget {
  const ThemeScreen({super.key, this.onboarding = false, this.onBack, this.onStart});

  /// 온보딩 6/6: 지금 색으로도 시작할 수 있고, 고르면 [onStart]
  final bool onboarding;
  final VoidCallback? onBack;
  final Future<void> Function()? onStart;

  @override
  ConsumerState<ThemeScreen> createState() => _ThemeScreenState();
}

class _ThemeScreenState extends ConsumerState<ThemeScreen> {
  GmThemeId? _draft;
  bool _saving = false;

  @override
  Widget build(BuildContext context) {
    final current = ref.watch(themeProvider);
    final draft = _draft ?? current;
    return Theme(
      data: buildAppTheme(draft),
      child: Builder(
        builder: (context) {
          final c = context.colors;
          return Scaffold(
            backgroundColor: c.bg,
            appBar: AppBar(
              backgroundColor: c.bg,
              automaticallyImplyLeading: !widget.onboarding,
              leading: widget.onboarding
                  ? IconButton(
                      key: const Key('onboarding-back'),
                      tooltip: '뒤로',
                      onPressed: widget.onBack,
                      icon: Icon(Icons.chevron_left, color: c.ink),
                    )
                  : null,
              title: Text('화면 테마', style: GmText.title.copyWith(color: c.ink)),
              actions: [
                if (widget.onboarding)
                  Padding(
                    padding: const EdgeInsets.only(right: GmSpace.s5),
                    child: Center(
                      child: Text('6 / 6', style: GmText.label.copyWith(color: c.inkSoft)),
                    ),
                  ),
              ],
            ),
            body: SafeArea(
              top: false,
              child: Padding(
                padding: const EdgeInsets.symmetric(horizontal: GmSpace.s5),
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.stretch,
                  children: [
                    Text('마음에 드는 색을 골라주세요', style: GmText.title.copyWith(color: c.ink)),
                    const SizedBox(height: GmSpace.s2),
                    Text('모두 무료예요. 마이에서 언제든 바꿀 수 있어요.', style: GmText.bodySm.copyWith(color: c.inkSoft)),
                    const SizedBox(height: GmSpace.s4),
                    Expanded(
                      child: SingleChildScrollView(
                        child: LayoutBuilder(
                          builder: (context, constraints) {
                            // 한 줄에 셋, 큰 화면에서도 휴대폰 크기 미리보기
                            final width = ((constraints.maxWidth - GmSpace.s3 * 2) / 3).clamp(0.0, 120.0);
                            return Wrap(
                              spacing: GmSpace.s3,
                              runSpacing: GmSpace.s3,
                              children: [
                                for (final theme in GmThemeId.values)
                                  SizedBox(
                                    width: width,
                                    height: width / 0.62,
                                    child: _ThemePreview(
                                      key: Key('theme-${theme.name}'),
                                      theme: theme,
                                      selected: theme == draft,
                                      onTap: () => setState(() => _draft = theme),
                                    ),
                                  ),
                              ],
                            );
                          },
                        ),
                      ),
                    ),
                    if (widget.onboarding) ...[
                      Text('시작 선물로 별사탕을 드려요', style: GmText.bodySm.copyWith(color: c.inkSoft)),
                      const SizedBox(height: GmSpace.s2),
                      GmButton(
                        key: const Key('onboarding-start'),
                        label: '이 색으로 시작',
                        loading: _saving,
                        onPressed: _saving ? null : () => _start(draft, current),
                      ),
                    ] else
                      GmButton(
                        label: '이 색으로 저장',
                        loading: _saving,
                        onPressed: _saving || draft == current ? null : () => _save(draft),
                      ),
                    const SizedBox(height: GmSpace.s4),
                  ],
                ),
              ),
            ),
          );
        },
      ),
    );
  }

  Future<void> _start(GmThemeId theme, GmThemeId current) async {
    setState(() => _saving = true);
    try {
      if (theme != current) await ref.read(themeProvider.notifier).choose(theme);
      await widget.onStart?.call();
    } on ApiException catch (e) {
      _error(e.message);
    } catch (_) {
      _error(_saveFailure);
    } finally {
      if (mounted) setState(() => _saving = false);
    }
  }

  Future<void> _save(GmThemeId theme) async {
    setState(() => _saving = true);
    try {
      await ref.read(themeProvider.notifier).choose(theme);
      if (!mounted) return;
      final messenger = ScaffoldMessenger.of(context);
      Navigator.of(context).pop();
      messenger.showSnackBar(const SnackBar(content: Text('화면 테마를 바꿨어요')));
    } on ApiException catch (e) {
      _error(e.message);
    } catch (_) {
      _error(_saveFailure);
    } finally {
      if (mounted) setState(() => _saving = false);
    }
  }

  static const _saveFailure = '저장하지 못했어요. 잠시 뒤 다시 해 주세요';

  void _error(String message) {
    if (mounted) ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(message)));
  }
}

/// 작은 화면 미리보기: 바탕 · 방 벽 · 바닥 · 주 버튼
class _ThemePreview extends StatelessWidget {
  const _ThemePreview({super.key, required this.theme, required this.selected, required this.onTap});

  final GmThemeId theme;
  final bool selected;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    final t = GmColors.of(theme);
    final ink = context.colors.ink;
    return Semantics(
      button: true,
      selected: selected,
      label: theme.label,
      child: GestureDetector(
        onTap: onTap,
        child: Column(
          children: [
            Expanded(
              child: Container(
                padding: const EdgeInsets.all(GmSpace.s2),
                decoration: BoxDecoration(
                  color: t.bg,
                  borderRadius: BorderRadius.circular(GmRadius.lg),
                  border: Border.all(color: selected ? t.primary : t.line, width: selected ? 3 : 1),
                ),
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.stretch,
                  children: [
                    Expanded(
                      child: ClipRRect(
                        borderRadius: BorderRadius.circular(GmRadius.md),
                        child: Column(
                          crossAxisAlignment: CrossAxisAlignment.stretch,
                          children: [
                            Expanded(flex: 3, child: ColoredBox(color: t.roomWall)),
                            Expanded(flex: 2, child: ColoredBox(color: t.roomFloor)),
                          ],
                        ),
                      ),
                    ),
                    const SizedBox(height: GmSpace.s2),
                    Container(
                      height: 22,
                      alignment: Alignment.center,
                      decoration: BoxDecoration(color: t.primary, borderRadius: BorderRadius.circular(GmRadius.pill)),
                      child: Text('혈당 적기', style: GmText.label.copyWith(color: t.onPrimary)),
                    ),
                  ],
                ),
              ),
            ),
            const SizedBox(height: GmSpace.s2),
            Row(
              mainAxisAlignment: MainAxisAlignment.center,
              children: [
                if (selected) ...[Icon(Icons.check_circle, size: 16, color: t.primary), const SizedBox(width: 4)],
                Text(theme.label, style: GmText.bodyStrong.copyWith(color: ink)),
              ],
            ),
          ],
        ),
      ),
    );
  }
}
