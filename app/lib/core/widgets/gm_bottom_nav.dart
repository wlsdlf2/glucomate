import 'package:material_ui/material_ui.dart';

import '../theme/gm_colors.dart';
import '../theme/gm_tokens.dart';

/// 하단 메뉴: 오늘 · 기록 · 인사이트 · 마이. 높이 58px, 위에 line 1px.
/// 현재 메뉴는 ink 굵게 + 위쪽 primary 표시, 나머지는 ink-soft.
class GmBottomNav extends StatelessWidget {
  const GmBottomNav({super.key, required this.currentIndex, required this.onTap});

  static const labels = ['오늘', '기록', '인사이트', '마이'];

  final int currentIndex;
  final ValueChanged<int> onTap;

  @override
  Widget build(BuildContext context) {
    final c = context.colors;
    return DecoratedBox(
      decoration: BoxDecoration(
        color: c.bg,
        border: Border(top: BorderSide(color: c.line)),
      ),
      child: SafeArea(
        top: false,
        child: SizedBox(
          height: GmSize.bottomNav,
          child: Row(
            children: [
              for (var i = 0; i < labels.length; i++)
                Expanded(
                  child: Semantics(
                    selected: i == currentIndex,
                    button: true,
                    child: InkWell(
                      onTap: () => onTap(i),
                      child: Column(
                        mainAxisAlignment: MainAxisAlignment.center,
                        children: [
                          Container(
                            width: 18,
                            height: 4,
                            decoration: BoxDecoration(
                              color: i == currentIndex ? c.primary : Colors.transparent,
                              borderRadius: BorderRadius.circular(GmRadius.pill),
                            ),
                          ),
                          const SizedBox(height: GmSpace.s1),
                          Text(
                            labels[i],
                            style: (i == currentIndex ? GmText.bodyStrong : GmText.body).copyWith(
                              color: i == currentIndex ? c.ink : c.inkSoft,
                            ),
                          ),
                        ],
                      ),
                    ),
                  ),
                ),
            ],
          ),
        ),
      ),
    );
  }
}
