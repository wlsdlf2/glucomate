import 'package:flutter_test/flutter_test.dart';
import 'package:glucomate/core/widgets/gm_choice_chip.dart';

/// 그 글자의 선택 칩이 선택돼 있는지
bool chipSelected(WidgetTester tester, String label) => tester
    .widget<GmChoiceChip>(
      find
          .ancestor(of: find.text(label), matching: find.byType(GmChoiceChip))
          .first,
    )
    .selected;
