import 'package:material_ui/material_ui.dart';

import '../../core/widgets/gm_screen.dart';

class TodayScreen extends StatelessWidget {
  const TodayScreen({super.key});

  @override
  Widget build(BuildContext context) {
    return const GmScreen(key: Key('screen-today'), title: '오늘', child: SizedBox.shrink());
  }
}
