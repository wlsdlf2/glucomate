import 'package:material_ui/material_ui.dart';

import '../theme/gm_colors.dart';
import '../theme/gm_tokens.dart';

enum GmButtonKind { primary, secondary }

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

  final String label;
  final VoidCallback? onPressed;
  final GmButtonKind kind;

  /// 저장 중에는 다시 누를 수 없게 한다
  final bool loading;

  @override
  Widget build(BuildContext context) {
    final c = context.colors;
    final primary = kind == GmButtonKind.primary;
    final background = primary ? c.primary : c.surface;
    final foreground = primary ? c.onPrimary : c.ink;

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
          overlayColor: WidgetStatePropertyAll(primary ? Colors.transparent : c.primaryTint),
        ),
        child: loading
            ? SizedBox.square(dimension: 22, child: CircularProgressIndicator(strokeWidth: 2.5, color: foreground))
            : Text(label),
      ),
    );
  }
}
