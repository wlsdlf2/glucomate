import 'package:material_ui/material_ui.dart';

import '../../core/theme/gm_colors.dart';
import '../../core/theme/gm_tokens.dart';

/// 별사탕 잔액 (디자인 머리의 '별사탕 24': 홈 · 상점 · 방 꾸미기)
class StarBalance extends StatelessWidget {
  const StarBalance({super.key, required this.balance});

  final int balance;

  @override
  Widget build(BuildContext context) {
    final c = context.colors;
    return Semantics(
      label: '별사탕 $balance개',
      excludeSemantics: true,
      child: Container(
        key: const Key('star-balance'),
        padding: const EdgeInsets.symmetric(horizontal: GmSpace.s3, vertical: GmSpace.s1),
        decoration: BoxDecoration(color: c.surface, borderRadius: BorderRadius.circular(GmRadius.pill)),
        child: Row(
          mainAxisSize: MainAxisSize.min,
          children: [
            Icon(Icons.star_rounded, size: 18, color: c.star),
            const SizedBox(width: GmSpace.s1),
            Text('$balance', style: GmText.bodyStrong.copyWith(color: c.ink)),
          ],
        ),
      ),
    );
  }
}
