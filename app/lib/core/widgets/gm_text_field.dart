import 'package:material_ui/material_ui.dart';

import '../theme/gm_colors.dart';
import '../theme/gm_tokens.dart';

/// 입력창: surface 바탕, line 테두리, radius-md
class GmTextField extends StatelessWidget {
  const GmTextField({super.key, required this.controller, this.hint, this.label, this.onSubmitted});

  final TextEditingController controller;
  final String? hint;
  final String? label;
  final ValueChanged<String>? onSubmitted;

  @override
  Widget build(BuildContext context) {
    final c = context.colors;
    OutlineInputBorder border(Color color) => OutlineInputBorder(
      borderRadius: BorderRadius.circular(GmRadius.md),
      borderSide: BorderSide(color: color, width: 1.5),
    );
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        if (label != null) ...[
          Text(label!, style: GmText.label.copyWith(color: c.inkSoft)),
          const SizedBox(height: GmSpace.s2),
        ],
        TextField(
          controller: controller,
          onSubmitted: onSubmitted,
          style: GmText.body.copyWith(color: c.ink),
          decoration: InputDecoration(
            hintText: hint,
            hintStyle: GmText.body.copyWith(color: c.inkSoft),
            filled: true,
            fillColor: c.surface,
            contentPadding: const EdgeInsets.symmetric(horizontal: GmSpace.s4, vertical: GmSpace.s4),
            enabledBorder: border(c.line),
            focusedBorder: border(c.primary),
          ),
        ),
      ],
    );
  }
}
