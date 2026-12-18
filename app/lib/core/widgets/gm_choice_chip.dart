import 'package:material_ui/material_ui.dart';

import '../theme/gm_colors.dart';
import '../theme/gm_tokens.dart';

/// 높이 40px 알약 선택 칩. 선택: ink 바탕 + on-ink, 선택 안 됨: surface + line 테두리.
class GmChoiceChip extends StatelessWidget {
  const GmChoiceChip({super.key, required this.label, required this.selected, required this.onTap});

  final String label;
  final bool selected;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    final c = context.colors;
    return Semantics(
      selected: selected,
      button: true,
      child: Material(
        color: selected ? c.ink : c.surface,
        shape: StadiumBorder(side: BorderSide(color: selected ? c.ink : c.line, width: 1.5)),
        child: InkWell(
          customBorder: const StadiumBorder(),
          onTap: onTap,
          child: ConstrainedBox(
            constraints: const BoxConstraints(minHeight: GmSize.minTouch, minWidth: GmSize.minTouch),
            child: Padding(
              padding: const EdgeInsets.symmetric(horizontal: GmSpace.s5),
              child: Center(
                widthFactor: 1,
                child: Text(label, style: GmText.body.copyWith(color: selected ? c.onInk : c.ink)),
              ),
            ),
          ),
        ),
      ),
    );
  }
}
