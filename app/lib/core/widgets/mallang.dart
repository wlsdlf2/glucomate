import 'package:material_ui/material_ui.dart';

import '../theme/gm_colors.dart';

/// 말랑이 정지 그림 (평소 표정). 윤곽은 docs/design/README.md의 몸 path를 그대로 쓴다 (모양을 바꾸지 않음).
class Mallang extends StatelessWidget {
  const Mallang({super.key, this.width = 120, this.happy = false});

  final double width;

  /// 활짝 웃는 표정 (복귀 환영)
  final bool happy;

  /// 원본 viewBox: 104 126 142 132
  static const _viewBox = Rect.fromLTWH(104, 126, 142, 132);

  @override
  Widget build(BuildContext context) {
    return Semantics(
      label: '말랑이',
      image: true,
      child: CustomPaint(
        size: Size(width, width * _viewBox.height / _viewBox.width),
        painter: _MallangPainter(context.colors, happy: happy),
      ),
    );
  }
}

class _MallangPainter extends CustomPainter {
  _MallangPainter(this.c, {required this.happy});

  final GmColors c;
  final bool happy;

  static final _body = Path()
    ..moveTo(112, 236)
    ..cubicTo(108, 186, 136, 150, 175, 150)
    ..cubicTo(214, 150, 242, 186, 238, 236)
    ..cubicTo(238, 248, 220, 252, 175, 252)
    ..cubicTo(130, 252, 112, 248, 112, 236)
    ..close();

  // M175 150 q4 -14 16 -18 q-2 14 -16 18z (상대 좌표를 절대 좌표로)
  static final _leaf = Path()
    ..moveTo(175, 150)
    ..quadraticBezierTo(179, 136, 191, 132)
    ..quadraticBezierTo(189, 146, 175, 150)
    ..close();

  // M168 218 q7 7 14 0
  static final _mouth = Path()
    ..moveTo(168, 218)
    ..quadraticBezierTo(175, 225, 182, 218);

  // docs/design/screens/Comeback.dc.html의 눈 · 입
  static final _happyEyes = Path()
    ..moveTo(149, 207)
    ..quadraticBezierTo(156, 198, 163, 207)
    ..moveTo(187, 207)
    ..quadraticBezierTo(194, 198, 201, 207);
  static final _happyMouth = Path()
    ..moveTo(166, 216)
    ..quadraticBezierTo(175, 227, 184, 216)
    ..close();

  @override
  void paint(Canvas canvas, Size size) {
    final box = Mallang._viewBox;
    canvas
      ..scale(size.width / box.width, size.height / box.height)
      ..translate(-box.left, -box.top);

    final fill = Paint();
    canvas.drawPath(_body, fill..color = c.mallang);
    canvas.drawPath(
      _body,
      Paint()
        ..color = c.mallangLine
        ..style = PaintingStyle.stroke
        ..strokeWidth = 2,
    );
    canvas.drawPath(_leaf, fill..color = c.leaf);

    final line = Paint()
      ..color = c.ink
      ..style = PaintingStyle.stroke
      ..strokeWidth = 3
      ..strokeCap = StrokeCap.round;
    for (final x in [140.0, 210.0]) {
      canvas.drawOval(Rect.fromCenter(center: Offset(x, 220), width: 18, height: 10), fill..color = c.blush);
    }
    if (happy) {
      canvas
        ..drawPath(_happyEyes, line)
        ..drawPath(_happyMouth, fill..color = c.ink);
      return;
    }
    for (final x in [156.0, 194.0]) {
      canvas.drawOval(Rect.fromCenter(center: Offset(x, 206), width: 12, height: 14), fill..color = c.ink);
      canvas.drawCircle(Offset(x + 2, 204), 2, fill..color = c.mallang);
    }
    canvas.drawPath(_mouth, line);
  }

  @override
  bool shouldRepaint(_MallangPainter old) => old.c != c || old.happy != happy;
}
