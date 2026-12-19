import 'dart:math' as math;

import 'package:material_ui/material_ui.dart';

import '../theme/gm_colors.dart';

/// 방 아이템 그림 (디자인 Shop · Room의 모양을 단순화해 코드로 그린다). 모르는 키는 그리지 않는다
void paintRoomItem(Canvas canvas, String assetKey, Rect r, GmColors c) {
  final paint = Paint();
  switch (assetKey) {
    case 'plant_monstera':
      final pot = Path()
        ..moveTo(r.left + r.width * 0.25, r.top + r.height * 0.62)
        ..lineTo(r.right - r.width * 0.25, r.top + r.height * 0.62)
        ..lineTo(r.right - r.width * 0.32, r.bottom)
        ..lineTo(r.left + r.width * 0.32, r.bottom)
        ..close();
      for (final (dx, dy, angle) in [(-0.16, 0.32, -0.6), (0.16, 0.30, 0.6), (0.0, 0.18, 0.0)]) {
        canvas.save();
        canvas.translate(r.center.dx + r.width * dx, r.top + r.height * dy);
        canvas.rotate(angle);
        canvas.drawOval(
          Rect.fromCenter(center: Offset.zero, width: r.width * 0.34, height: r.height * 0.42),
          paint..color = const Color(0xFF57B394),
        );
        canvas.restore();
      }
      canvas.drawPath(pot, paint..color = const Color(0xFFE08A5C));
    case 'rug_cloud':
      final cloud = Paint()..color = c.surface;
      for (final (dx, w) in [(-0.28, 0.42), (0.0, 0.5), (0.28, 0.42)]) {
        canvas.drawOval(
          Rect.fromCenter(
            center: Offset(r.center.dx + r.width * dx, r.center.dy),
            width: r.width * w,
            height: r.height * 0.9,
          ),
          cloud,
        );
      }
    case 'wallpaper_stripe':
      final stripe = Paint()..color = c.surface.withValues(alpha: 0.55);
      final step = r.width / 8;
      for (var x = r.left + step / 2; x < r.right; x += step) {
        canvas.drawRect(Rect.fromLTWH(x, r.top, step * 0.28, r.height), stripe);
      }
    case 'frame_star':
      final frame = RRect.fromRectAndRadius(r, Radius.circular(r.width * 0.12));
      canvas.drawRRect(frame, paint..color = c.surface);
      canvas.drawRRect(frame.deflate(r.width * 0.1), paint..color = c.primaryTint);
      canvas.drawPath(_star(r.center, r.width * 0.26), paint..color = c.star);
    case 'cushion':
      canvas.drawRRect(
        RRect.fromRectAndRadius(
          Rect.fromLTWH(r.left, r.top + r.height * 0.45, r.width, r.height * 0.55),
          Radius.circular(r.height * 0.22),
        ),
        paint..color = const Color(0xFFFFD0DC),
      );
    case 'lamp_stand':
      final poleX = r.center.dx;
      canvas.drawRect(
        Rect.fromLTWH(poleX - r.width * 0.04, r.top + r.height * 0.3, r.width * 0.08, r.height * 0.66),
        paint..color = c.inkSoft,
      );
      canvas.drawRRect(
        RRect.fromRectAndRadius(
          Rect.fromCenter(
            center: Offset(poleX, r.bottom - r.height * 0.03),
            width: r.width * 0.5,
            height: r.height * 0.06,
          ),
          const Radius.circular(3),
        ),
        paint,
      );
      final shade = Path()
        ..moveTo(r.left + r.width * 0.22, r.top + r.height * 0.32)
        ..lineTo(r.right - r.width * 0.22, r.top + r.height * 0.32)
        ..lineTo(r.right - r.width * 0.34, r.top)
        ..lineTo(r.left + r.width * 0.34, r.top)
        ..close();
      canvas.drawPath(shade, paint..color = c.star);
  }
}

Path _star(Offset center, double radius) {
  final path = Path();
  for (var i = 0; i < 10; i++) {
    final r = i.isEven ? radius : radius * 0.45;
    final a = -math.pi / 2 + i * math.pi / 5;
    final p = center + Offset(math.cos(a) * r, math.sin(a) * r);
    i == 0 ? path.moveTo(p.dx, p.dy) : path.lineTo(p.dx, p.dy);
  }
  return path..close();
}

/// 상점 · 방 꾸미기 카드의 아이템 그림
class RoomItemArt extends StatelessWidget {
  const RoomItemArt({super.key, required this.assetKey, this.size = 56});

  final String assetKey;
  final double size;

  @override
  Widget build(BuildContext context) {
    final c = context.colors;
    return SizedBox(
      width: size,
      height: size,
      child: CustomPaint(painter: _ArtPainter(assetKey, c)),
    );
  }
}

class _ArtPainter extends CustomPainter {
  _ArtPainter(this.assetKey, this.c);

  final String assetKey;
  final GmColors c;

  @override
  void paint(Canvas canvas, Size size) {
    final r = Offset.zero & size;
    if (assetKey == 'wallpaper_stripe') {
      canvas.drawRRect(RRect.fromRectAndRadius(r, const Radius.circular(8)), Paint()..color = c.roomWall);
    }
    if (assetKey == 'rug_cloud') {
      canvas.drawRRect(RRect.fromRectAndRadius(r, const Radius.circular(8)), Paint()..color = c.roomFloor);
    }
    paintRoomItem(canvas, assetKey, assetKey == 'rug_cloud' ? r.deflate(size.width * 0.12) : r, c);
  }

  @override
  bool shouldRepaint(_ArtPainter old) => old.assetKey != assetKey || old.c != c;
}
