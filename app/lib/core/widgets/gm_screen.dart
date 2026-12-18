import 'package:material_ui/material_ui.dart';

import '../theme/gm_colors.dart';
import '../theme/gm_tokens.dart';

/// 화면 머리(title-xl 제목) + 본문. 좌우 여백 space-5.
class GmScreen extends StatelessWidget {
  const GmScreen({super.key, required this.title, required this.child, this.trailing});

  final String title;
  final Widget? trailing;
  final Widget child;

  @override
  Widget build(BuildContext context) {
    return SafeArea(
      bottom: false,
      child: Padding(
        padding: const EdgeInsets.symmetric(horizontal: GmSpace.s5),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            const SizedBox(height: GmSpace.s4),
            Row(
              children: [
                Expanded(
                  child: Text(title, style: GmText.titleXl.copyWith(color: context.colors.ink)),
                ),
                ?trailing,
              ],
            ),
            const SizedBox(height: GmSpace.s4),
            Expanded(child: child),
          ],
        ),
      ),
    );
  }
}
