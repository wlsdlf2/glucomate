import 'package:material_ui/material_ui.dart';

/// 카카오 로그인 말풍선 심볼. 모양은 카카오 리소스 다운로드의 `kakao_login_light.svg` 경로 그대로이고,
/// 버튼 규정상 모양 · 비율 · 색(검정)을 바꾸지 않는다.
class KakaoSymbol extends StatelessWidget {
  const KakaoSymbol({super.key, this.width = 18});

  final double width;

  @override
  Widget build(BuildContext context) =>
      CustomPaint(size: Size(width, width * _Painter.height / _Painter.width), painter: const _Painter());
}

class _Painter extends CustomPainter {
  const _Painter();

  /// SVG에서 심볼이 차지하는 자리: x 13~35, y 14~35
  static const width = 22.0;
  static const height = 21.0;

  @override
  void paint(Canvas canvas, Size size) {
    final path = Path()
      ..moveTo(24.0014, 14)
      ..cubicTo(17.9241, 14, 13, 18.0219, 13, 22.9825)
      ..cubicTo(13, 26.1711, 15.0368, 28.9728, 18.1057, 30.5656)
      ..lineTo(17.0681, 34.5677)
      ..cubicTo(17.0295, 34.6871, 17.0598, 34.8151, 17.1424, 34.9033)
      ..cubicTo(17.2029, 34.9659, 17.2855, 35, 17.3653, 35)
      ..cubicTo(17.4341, 35, 17.5029, 34.9772, 17.5607, 34.9289)
      ..lineTo(22.0196, 31.8171)
      ..cubicTo(22.661, 31.911, 23.3215, 31.9622, 23.9986, 31.9622)
      ..cubicTo(30.0732, 31.9622, 35, 27.9403, 35, 22.9797)
      ..cubicTo(35, 18.0191, 30.0759, 14, 24.0014, 14)
      ..close();
    canvas
      ..scale(size.width / width)
      ..translate(-13, -14)
      ..drawPath(path, Paint()..color = const Color(0xFF000000));
  }

  @override
  bool shouldRepaint(_Painter oldDelegate) => false;
}
