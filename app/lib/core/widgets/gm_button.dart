import 'package:material_ui/material_ui.dart';

import '../theme/gm_colors.dart';
import '../theme/gm_tokens.dart';

/// primary: 화면의 주 행동, secondary: 흰 바탕, emergency: ink 바탕 (긴급 연락처럼 눈에 띄어야 하는 행동)
enum GmButtonKind { primary, secondary, emergency }

/// 높이 52px 알약 버튼. 한 화면에 primary는 하나만 (design-system.md 원칙 4).
class GmButton extends StatelessWidget {
  const GmButton({
    super.key,
    required this.label,
    required this.onPressed,
    this.kind = GmButtonKind.primary,
    this.loading = false,
  });

  const GmButton.secondary({super.key, required this.label, required this.onPressed, this.loading = false})
    : kind = GmButtonKind.secondary;

  const GmButton.emergency({super.key, required this.label, required this.onPressed, this.loading = false})
    : kind = GmButtonKind.emergency;

  final String label;
  final VoidCallback? onPressed;
  final GmButtonKind kind;

  /// 저장 중에는 다시 누를 수 없게 한다
  final bool loading;

  @override
  Widget build(BuildContext context) {
    final c = context.colors;
    final primary = kind == GmButtonKind.primary;
    final background = switch (kind) {
      GmButtonKind.primary => c.primary,
      GmButtonKind.secondary => c.surface,
      GmButtonKind.emergency => c.ink,
    };
    final foreground = switch (kind) {
      GmButtonKind.primary => c.onPrimary,
      GmButtonKind.secondary => c.ink,
      GmButtonKind.emergency => c.onInk,
    };

    return SizedBox(
      height: GmSize.button,
      width: double.infinity,
      child: FilledButton(
        onPressed: loading ? null : onPressed,
        style: ButtonStyle(
          shape: const WidgetStatePropertyAll(StadiumBorder()),
          textStyle: const WidgetStatePropertyAll(GmText.button),
          foregroundColor: WidgetStatePropertyAll(foreground),
          backgroundColor: WidgetStateProperty.resolveWith((states) {
            if (states.contains(WidgetState.disabled)) return background.withValues(alpha: 0.5);
            if (primary && states.contains(WidgetState.pressed)) return c.primaryPressed;
            return background;
          }),
          overlayColor: WidgetStatePropertyAll(kind == GmButtonKind.secondary ? c.primaryTint : Colors.transparent),
        ),
        child: loading
            ? SizedBox.square(dimension: 22, child: CircularProgressIndicator(strokeWidth: 2.5, color: foreground))
            : Text(label),
      ),
    );
  }
}
