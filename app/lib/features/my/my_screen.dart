import 'package:material_ui/material_ui.dart';

import '../../core/widgets/gm_screen.dart';

class MyScreen extends StatelessWidget {
  const MyScreen({super.key});

  @override
  Widget build(BuildContext context) {
    return const GmScreen(key: Key('screen-my'), title: '마이', child: SizedBox.shrink());
  }
}
