import 'package:material_ui/material_ui.dart';

import '../../core/widgets/gm_screen.dart';

class InsightScreen extends StatelessWidget {
  const InsightScreen({super.key});

  @override
  Widget build(BuildContext context) {
    return const GmScreen(key: Key('screen-insight'), title: '인사이트', child: SizedBox.shrink());
  }
}
