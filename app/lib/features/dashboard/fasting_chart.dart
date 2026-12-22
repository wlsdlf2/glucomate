import 'dart:math' as math;

import 'package:material_ui/material_ui.dart';

import '../../core/theme/gm_colors.dart';
import '../../core/theme/gm_tokens.dart';
import 'dashboard.dart';

const _weekdays = ['월', '화', '수', '목', '금', '토', '일'];

/// 일별 공복 추이. 목표 범위를 띠로 깔고, 누른 날(처음에는 가장 최근)의 값을 위에 적는다.
/// 이어진 날끼리만 선으로 잇는다 (재지 않은 날의 값을 있는 것처럼 보이지 않게)
class FastingChart extends StatefulWidget {
  const FastingChart({super.key, required this.summary});

  final DashboardSummary summary;

  @override
  State<FastingChart> createState() => _FastingChartState();
}

class _FastingChartState extends State<FastingChart> {
  FastingPoint? _picked;

  DashboardSummary get _s => widget.summary;

  void _pick(double x, double width) {
    final day = (x / width * _s.days).floor().clamp(0, _s.days - 1);
    setState(
      () => _picked = _s.fastingDays.reduce(
        (a, b) => (_dayIndex(_s, a) - day).abs() <= (_dayIndex(_s, b) - day).abs() ? a : b,
      ),
    );
  }

  @override
  Widget build(BuildContext context) {
    final c = context.colors;
    final small = GmText.label.copyWith(color: c.inkSoft, fontWeight: FontWeight.w400);
    final points = _s.fastingDays;
    if (points.isEmpty) {
      return SizedBox(
        height: 120,
        child: Center(
          child: Text('이 기간에는 공복 기록이 없어요', style: GmText.body.copyWith(color: c.inkSoft)),
        ),
      );
    }
    final picked = _picked ?? points.last;
    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        Row(
          children: [
            Container(
              width: 12,
              height: 12,
              decoration: BoxDecoration(color: c.primaryTint, borderRadius: BorderRadius.circular(3)),
            ),
            const SizedBox(width: GmSpace.s1),
            Expanded(child: Text('목표 범위 ${_s.fasting.min}–${_s.fasting.max}', style: small)),
            Text(
              '${picked.date.month}월 ${picked.date.day}일 · ${picked.valueMgDl}',
              style: GmText.bodyStrong.copyWith(color: c.ink),
            ),
          ],
        ),
        const SizedBox(height: GmSpace.s2),
        Semantics(
          label:
              '일별 공복 혈당. ${points.map((p) => '${p.date.month}월 ${p.date.day}일 ${p.valueMgDl}').join(', ')}. '
              '목표 범위 ${_s.fasting.min}에서 ${_s.fasting.max}',
          child: LayoutBuilder(
            builder: (context, box) => GestureDetector(
              behavior: HitTestBehavior.opaque,
              onTapDown: (d) => _pick(d.localPosition.dx, box.maxWidth),
              onHorizontalDragUpdate: (d) => _pick(d.localPosition.dx, box.maxWidth),
              child: CustomPaint(
                key: const Key('fasting-plot'),
                size: Size(box.maxWidth, 140),
                painter: _FastingPainter(summary: _s, picked: picked, colors: c),
              ),
            ),
          ),
        ),
        const SizedBox(height: GmSpace.s1),
        ExcludeSemantics(
          child: _s.days <= 7
              ? Row(
                  children: [
                    for (var i = 0; i < _s.days; i++)
                      Expanded(
                        child: Text(
                          _weekdays[DateTime(_s.from.year, _s.from.month, _s.from.day + i).weekday - 1],
                          textAlign: TextAlign.center,
                          style: small,
                        ),
                      ),
                  ],
                )
              : Row(
                  mainAxisAlignment: MainAxisAlignment.spaceBetween,
                  children: [
                    for (final i in [0, _s.days ~/ 2, _s.days - 1])
                      Text(shortDate(DateTime(_s.from.year, _s.from.month, _s.from.day + i)), style: small),
                  ],
                ),
        ),
      ],
    );
  }
}

/// 기간의 첫날부터 며칠째 (UTC로 바꿔 서머타임 23 · 25시간 날에도 어긋나지 않게)
int _dayIndex(DashboardSummary s, FastingPoint p) => DateTime.utc(
  p.date.year,
  p.date.month,
  p.date.day,
).difference(DateTime.utc(s.from.year, s.from.month, s.from.day)).inDays;

class _FastingPainter extends CustomPainter {
  _FastingPainter({required this.summary, required this.picked, required this.colors});

  final DashboardSummary summary;
  final FastingPoint picked;
  final GmColors colors;

  @override
  void paint(Canvas canvas, Size size) {
    final points = summary.fastingDays;
    final values = points.map((p) => p.valueMgDl);
    final low = math.min(summary.fasting.min, values.reduce(math.min)) - 10;
    final high = math.max(summary.fasting.max, values.reduce(math.max)) + 10;
    double y(int value) => size.height * (high - value) / (high - low);
    Offset at(FastingPoint p) => Offset(size.width * (_dayIndex(summary, p) + 0.5) / summary.days, y(p.valueMgDl));

    canvas.drawRRect(
      RRect.fromLTRBR(0, y(summary.fasting.max), size.width, y(summary.fasting.min), const Radius.circular(6)),
      Paint()..color = colors.primaryTint,
    );
    final line = Paint()
      ..color = colors.ink
      ..strokeWidth = 2
      ..strokeCap = StrokeCap.round;
    for (var i = 1; i < points.length; i++) {
      if (_dayIndex(summary, points[i]) - _dayIndex(summary, points[i - 1]) == 1) {
        canvas.drawLine(at(points[i - 1]), at(points[i]), line);
      }
    }
    final radius = summary.days <= 7 ? 4.0 : 3.0;
    for (final p in points.where((p) => p != picked)) {
      canvas.drawCircle(at(p), radius, Paint()..color = colors.ink);
    }
    canvas
      ..drawCircle(at(picked), 8, Paint()..color = colors.surface)
      ..drawCircle(at(picked), 6, Paint()..color = colors.primary);
  }

  @override
  bool shouldRepaint(_FastingPainter old) => old.summary != summary || old.picked != picked || old.colors != colors;
}
