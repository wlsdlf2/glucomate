import 'package:material_ui/material_ui.dart';

/// 화면 테마. 순서와 이름은 `docs/design/tokens.json`을 따른다.
enum GmThemeId {
  sky('하늘'),
  peach('복숭아'),
  lavender('라벤더'),
  mint('민트'),
  lemon('레몬');

  const GmThemeId(this.label);

  final String label;

  static const defaultTheme = GmThemeId.sky;
}

/// 디자인 토큰의 색. 이름은 tokens.json의 토큰 이름을 camelCase로 바꾼 것.
@immutable
class GmColors extends ThemeExtension<GmColors> {
  const GmColors({
    required this.bg,
    required this.roomWall,
    required this.roomFloor,
    required this.ink,
    required this.inkSoft,
    required this.line,
    required this.primary,
    required this.primaryPressed,
    required this.primaryTint,
    required this.questLabel,
    required this.rug,
    required this.rugLight,
  });

  // 테마마다 바뀌는 색
  final Color bg;
  final Color roomWall;
  final Color roomFloor;
  final Color ink;
  final Color inkSoft;
  final Color line;
  final Color primary;
  final Color primaryPressed;
  final Color primaryTint;
  final Color questLabel;
  final Color rug;
  final Color rugLight;

  // 모든 테마 공통
  Color get surface => const Color(0xFFFFFFFF);
  Color get onPrimary => const Color(0xFFFFFFFF);
  Color get onInk => const Color(0xFFF3F7FF);
  Color get rewardBg => const Color(0xFFFFF0C7);
  Color get rewardInk => const Color(0xFF8A5A00);
  Color get doneInk => const Color(0xFF2D5E50);
  Color get star => const Color(0xFFFFC14D);
  Color get starLine => const Color(0xFFB07A00);
  Color get mallang => const Color(0xFFFFFFFF);
  Color get mallangLine => const Color(0xFFDCE6F5);
  Color get blush => const Color(0xFFFFB3C7);
  Color get leaf => const Color(0xFF3E9C7F);

  static GmColors of(GmThemeId theme) => _themes[theme]!;

  /// tokens.json 토큰 이름으로 찾기
  Map<String, Color> get byToken => {
        'bg': bg,
        'room-wall': roomWall,
        'room-floor': roomFloor,
        'ink': ink,
        'ink-soft': inkSoft,
        'line': line,
        'primary': primary,
        'primary-pressed': primaryPressed,
        'primary-tint': primaryTint,
        'quest-label': questLabel,
        'rug': rug,
        'rug-light': rugLight,
        'surface': surface,
        'on-primary': onPrimary,
        'on-ink': onInk,
        'reward-bg': rewardBg,
        'reward-ink': rewardInk,
        'done-ink': doneInk,
        'star': star,
        'star-line': starLine,
        'mallang': mallang,
        'mallang-line': mallangLine,
        'blush': blush,
        'leaf': leaf,
      };

  static const _themes = {
    GmThemeId.sky: GmColors(
      bg: Color(0xFFE6F0FF),
      roomWall: Color(0xFFCFE2FF),
      roomFloor: Color(0xFFA9C6F5),
      ink: Color(0xFF1B2A4A),
      inkSoft: Color(0xFF4A5878),
      line: Color(0xFFC4D6F2),
      primary: Color(0xFF2F6BED),
      primaryPressed: Color(0xFF2456C4),
      primaryTint: Color(0xFFDCE8FF),
      questLabel: Color(0xFFA9C8FF),
      rug: Color(0xFFFFC93C),
      rugLight: Color(0xFFFFDB73),
    ),
    GmThemeId.peach: GmColors(
      bg: Color(0xFFFFE8DC),
      roomWall: Color(0xFFFFD3C0),
      roomFloor: Color(0xFFF3B69C),
      ink: Color(0xFF3A2430),
      inkSoft: Color(0xFF6B4E5A),
      line: Color(0xFFF3C9B6),
      primary: Color(0xFFD8366B),
      primaryPressed: Color(0xFFB0285A),
      primaryTint: Color(0xFFFFE1EA),
      questLabel: Color(0xFFFFB3C7),
      rug: Color(0xFF8ED9C4),
      rugLight: Color(0xFFA9E4D3),
    ),
    GmThemeId.lavender: GmColors(
      bg: Color(0xFFEEE8FF),
      roomWall: Color(0xFFDCD2FF),
      roomFloor: Color(0xFFBFAEF0),
      ink: Color(0xFF2A2346),
      inkSoft: Color(0xFF5B5478),
      line: Color(0xFFD3C8F3),
      primary: Color(0xFF6A4BD6),
      primaryPressed: Color(0xFF553BB3),
      primaryTint: Color(0xFFE6DEFF),
      questLabel: Color(0xFFC9B8FF),
      rug: Color(0xFFFFB3C7),
      rugLight: Color(0xFFFFD0DC),
    ),
    GmThemeId.mint: GmColors(
      bg: Color(0xFFE2F6EE),
      roomWall: Color(0xFFC6EBDC),
      roomFloor: Color(0xFF9ED3BE),
      ink: Color(0xFF173A33),
      inkSoft: Color(0xFF47655D),
      line: Color(0xFFBFE3D4),
      primary: Color(0xFF17765E),
      primaryPressed: Color(0xFF115F4B),
      primaryTint: Color(0xFFD2F5E8),
      questLabel: Color(0xFF9EE6CC),
      rug: Color(0xFFFFB38A),
      rugLight: Color(0xFFFFCBAE),
    ),
    GmThemeId.lemon: GmColors(
      bg: Color(0xFFFFF6D6),
      roomWall: Color(0xFFFFE9A8),
      roomFloor: Color(0xFFF5D27A),
      ink: Color(0xFF3B2E12),
      inkSoft: Color(0xFF6B5A35),
      line: Color(0xFFF0DC9C),
      primary: Color(0xFFC44A1F),
      primaryPressed: Color(0xFF9E3B18),
      primaryTint: Color(0xFFFFE3D6),
      questLabel: Color(0xFFFFC1A6),
      rug: Color(0xFF8ED9C4),
      rugLight: Color(0xFFA9E4D3),
    ),
  };

  @override
  GmColors copyWith() => this;

  @override
  GmColors lerp(GmColors? other, double t) {
    if (other == null) return this;
    Color mix(Color a, Color b) => Color.lerp(a, b, t)!;
    return GmColors(
      bg: mix(bg, other.bg),
      roomWall: mix(roomWall, other.roomWall),
      roomFloor: mix(roomFloor, other.roomFloor),
      ink: mix(ink, other.ink),
      inkSoft: mix(inkSoft, other.inkSoft),
      line: mix(line, other.line),
      primary: mix(primary, other.primary),
      primaryPressed: mix(primaryPressed, other.primaryPressed),
      primaryTint: mix(primaryTint, other.primaryTint),
      questLabel: mix(questLabel, other.questLabel),
      rug: mix(rug, other.rug),
      rugLight: mix(rugLight, other.rugLight),
    );
  }
}

extension GmColorsContext on BuildContext {
  GmColors get colors => Theme.of(this).extension<GmColors>()!;
}
