import 'package:material_ui/material_ui.dart';

import '../../core/widgets/gm_screen.dart';

class RecordsScreen extends StatelessWidget {
  const RecordsScreen({super.key});

  @override
  Widget build(BuildContext context) {
    return const GmScreen(key: Key('screen-records'), title: '기록', child: SizedBox.shrink());
  }
}
