import 'package:material_ui/material_ui.dart';

import '../theme/gm_colors.dart';
import '../theme/gm_tokens.dart';
import 'mallang.dart';
import 'room_item_art.dart';

/// 홈의 말랑이 방 (정지 그림): 벽 · 바닥 · 선반 · 창문 · 러그 위 말랑이 + 말풍선, 배치한 아이템. 움직임은 이후
class MallangRoom extends StatelessWidget {
  const MallangRoom({super.key, this.line, this.height = 280, this.placements = const {}});

  /// 말풍선 (없으면 숨김: 방 꾸미기 미리 보기)
  final String? line;
  final double height;

  /// 슬롯 → 아이템 그림 키
  final Map<String, String> placements;

  @override
  Widget build(BuildContext context) {
    final c = context.colors;
    return ClipRRect(
      borderRadius: BorderRadius.circular(GmRadius.xl),
      child: SizedBox(
        height: height,
        child: LayoutBuilder(
          builder: (context, constraints) {
            final width = constraints.maxWidth;
            return Stack(
              children: [
                Positioned.fill(child: CustomPaint(painter: _RoomPainter(c, placements))),
                Positioned(
                  left: 0,
                  right: 0,
                  bottom: height * 0.12,
                  child: Center(child: Mallang(width: width * 0.36)),
                ),
                if (line != null)
                  Positioned(
                    left: width * 0.07,
                    top: height * 0.38,
                    child: _SpeechBubble(line: line!),
                  ),
              ],
            );
          },
        ),
      ),
    );
  }
}

class _SpeechBubble extends StatelessWidget {
  const _SpeechBubble({required this.line});

  final String line;

  @override
  Widget build(BuildContext context) {
    final c = context.colors;
    return Container(
      key: const Key('mallang-line'),
      padding: const EdgeInsets.symmetric(horizontal: GmSpace.s3, vertical: GmSpace.s2),
      decoration: BoxDecoration(
        color: c.surface,
        borderRadius: const BorderRadius.only(
          topLeft: Radius.circular(GmRadius.md),
          topRight: Radius.circular(GmRadius.md),
          bottomRight: Radius.circular(GmRadius.md),
          bottomLeft: Radius.circular(4),
        ),
      ),
      child: Text(line, style: GmText.bodySm.copyWith(color: c.ink)),
    );
  }
}

class _RoomPainter extends CustomPainter {
  _RoomPainter(this.c, this.placements);

  final GmColors c;
  final Map<String, String> placements;

  @override
  void paint(Canvas canvas, Size size) {
    final w = size.width;
    final h = size.height;
    final paint = Paint();
    final floorTop = h * 0.65;

    canvas.drawRect(Rect.fromLTWH(0, 0, w, floorTop), paint..color = c.roomWall);
    canvas.drawRect(Rect.fromLTWH(0, floorTop, w, h - floorTop), paint..color = c.roomFloor);
    if (placements['WALLPAPER'] case final wallpaper?) {
      paintRoomItem(canvas, wallpaper, Rect.fromLTWH(0, 0, w, floorTop), c);
    }
    if (placements['WALL_LEFT'] case final frame?) {
      paintRoomItem(canvas, frame, Rect.fromLTWH(w * 0.4, h * 0.08, w * 0.14, w * 0.14), c);
    }

    // 창문
    final window = RRect.fromRectAndRadius(
      Rect.fromLTWH(w * 0.63, h * 0.15, w * 0.26, h * 0.27),
      const Radius.circular(12),
    );
    canvas.drawRRect(window, paint..color = c.surface);
    final glass = window.deflate(8);
    canvas.drawRRect(glass, paint..color = c.primaryTint);
    canvas.drawRect(Rect.fromLTWH(glass.center.dx - 2, glass.top, 4, glass.height), paint..color = c.surface);
    canvas.drawCircle(
      Offset(glass.right - glass.width * 0.22, glass.top + glass.height * 0.28),
      glass.height * 0.13,
      paint..color = c.star,
    );

    // 선반과 화분 · 책
    final shelfY = h * 0.33;
    canvas.drawRRect(
      RRect.fromRectAndRadius(Rect.fromLTWH(w * 0.09, shelfY, w * 0.27, 8), const Radius.circular(4)),
      paint..color = c.line,
    );
    canvas.drawRRect(
      RRect.fromRectAndRadius(Rect.fromLTWH(w * 0.12, shelfY - 22, 26, 22), const Radius.circular(4)),
      paint..color = c.rugLight,
    );
    canvas.drawRRect(
      RRect.fromRectAndRadius(Rect.fromLTWH(w * 0.21, shelfY - 30, 16, 30), const Radius.circular(3)),
      paint..color = c.primary,
    );
    canvas.drawRRect(
      RRect.fromRectAndRadius(Rect.fromLTWH(w * 0.25, shelfY - 20, 14, 20), const Radius.circular(3)),
      paint..color = c.star,
    );

    // 러그 (산 러그가 있으면 그것으로)
    final rug = Rect.fromCenter(center: Offset(w / 2, h * 0.86), width: w * 0.72, height: h * 0.18);
    if (placements['RUG'] case final bought?) {
      paintRoomItem(canvas, bought, rug, c);
    } else {
      canvas.drawOval(rug, paint..color = c.rug);
      canvas.drawOval(rug.deflate(rug.height * 0.15), paint..color = c.rugLight);
    }

    // 바닥 소품
    final itemSize = w * 0.17;
    if (placements['FLOOR_LEFT'] case final left?) {
      paintRoomItem(canvas, left, Rect.fromLTWH(w * 0.05, h * 0.9 - itemSize, itemSize, itemSize), c);
    }
    if (placements['FLOOR_RIGHT'] case final right?) {
      paintRoomItem(canvas, right, Rect.fromLTWH(w * 0.78, h * 0.9 - itemSize, itemSize, itemSize), c);
    }
  }

  @override
  bool shouldRepaint(_RoomPainter oldDelegate) => oldDelegate.c != c || oldDelegate.placements != placements;
}
