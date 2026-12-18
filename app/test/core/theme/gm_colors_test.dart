import 'dart:convert';
import 'dart:io';
import 'dart:math' as math;

import 'package:material_ui/material_ui.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:glucomate/core/theme/gm_colors.dart';

/// 디자인 토큰 원본. 테마 색은 이 파일과 같아야 한다.
final _tokens = jsonDecode(
  File('../docs/design/tokens.json').readAsStringSync(),
) as Map<String, dynamic>;

Color _hex(String value) =>
    Color(int.parse('FF${value.substring(1)}', radix: 16));

/// WCAG 2.x 대비율
double _contrast(Color a, Color b) {
  double channel(double c) =>
      c <= 0.03928 ? c / 12.92 : math.pow((c + 0.055) / 1.055, 2.4).toDouble();
  double luminance(Color c) =>
      0.2126 * channel(c.r) + 0.7152 * channel(c.g) + 0.0722 * channel(c.b);
  final la = luminance(a), lb = luminance(b);
  return (math.max(la, lb) + 0.05) / (math.min(la, lb) + 0.05);
}

void main() {
  test('테마는 하늘 · 복숭아 · 라벤더 · 민트 · 레몬 5종이고 기본은 하늘이다', () {
    final ids = (_tokens['color']['themes'] as List)
        .map((t) => t['id'])
        .toList();

    expect(GmThemeId.values.map((t) => t.name), ids);
    expect(GmThemeId.defaultTheme, GmThemeId.sky);
  });

  group('모든 테마의 색이 tokens.json과 같다', () {
    for (final theme in GmThemeId.values) {
      test(theme.name, () {
        final colors = GmColors.of(theme).byToken;

        for (final token in _tokens['color']['tokens'] as List) {
          final values = token['value'] as Map<String, dynamic>;
          // 테마 공통 색은 sky 값 하나만 있다
          final expected = _hex(
            (values[theme.name] ?? values['sky']) as String,
          );
          expect(
            colors[token['name']],
            expected,
            reason: '${theme.name}의 ${token['name']}',
          );
        }
        expect(
          colors.keys,
          hasLength((_tokens['color']['tokens'] as List).length),
        );
      });
    }
  });

  group('모든 테마에서 글자 대비가 4.5:1 이상이다', () {
    for (final theme in GmThemeId.values) {
      test(theme.name, () {
        final c = GmColors.of(theme);

        expect(
          _contrast(c.inkSoft, c.bg),
          greaterThanOrEqualTo(4.5),
          reason: 'bg 위 보조 글자',
        );
        expect(
          _contrast(c.inkSoft, c.roomWall),
          greaterThanOrEqualTo(4.5),
          reason: '방 벽 위 보조 글자',
        );
        expect(
          _contrast(c.inkSoft, c.surface),
          greaterThanOrEqualTo(4.5),
          reason: '카드 위 보조 글자',
        );
        expect(
          _contrast(c.onPrimary, c.primary),
          greaterThanOrEqualTo(4.5),
          reason: '주 버튼 글자',
        );
        expect(
          _contrast(c.onInk, c.ink),
          greaterThanOrEqualTo(4.5),
          reason: '실험 카드 글자',
        );
        expect(
          _contrast(c.rewardInk, c.rewardBg),
          greaterThanOrEqualTo(4.5),
          reason: '보상 칩 글자',
        );
        expect(
          _contrast(c.doneInk, c.roomWall),
          greaterThanOrEqualTo(4.5),
          reason: '완료 표시',
        );
      });
    }
  });
}
