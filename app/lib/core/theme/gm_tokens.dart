import 'package:material_ui/material_ui.dart';

/// 간격 (tokens.json spacing)
abstract final class GmSpace {
  static const s1 = 4.0; // 수치와 단위 사이
  static const s2 = 8.0; // 타일 사이
  static const s3 = 12.0; // 카드 안 요소 사이
  static const s4 = 16.0; // 카드 안쪽 여백
  static const s5 = 20.0; // 화면 좌우 여백
}

/// 모서리 (tokens.json radius)
abstract final class GmRadius {
  static const md = 18.0; // 할 일 타일, 입력창
  static const lg = 22.0; // 카드, 실험 카드
  static const xl = 28.0; // 말랑이 방
  static const pill = 999.0; // 버튼, 칩
}

/// 크기 (design-system.md)
abstract final class GmSize {
  static const minTouch = 44.0;
  static const button = 52.0;
  static const chip = 40.0;
  static const bottomNav = 58.0;
}

/// 글자 (tokens.json type). 색은 테마에서 입힌다.
abstract final class GmText {
  static const display = 'DoHyeon';
  static const sans = 'NotoSansKR';

  // Do Hyeon은 굵기가 하나뿐이라 굵게를 주지 않는다
  static const numberXl = TextStyle(fontFamily: display, fontSize: 56, height: 60 / 56);
  static const titleXl = TextStyle(fontFamily: display, fontSize: 26, height: 32 / 26);
  static const title = TextStyle(fontFamily: display, fontSize: 22, height: 28 / 22);
  static const cardTitle = TextStyle(fontFamily: display, fontSize: 18, height: 25 / 18);
  static const button = TextStyle(fontFamily: display, fontSize: 19, height: 24 / 19);

  static const body = TextStyle(fontFamily: sans, fontSize: 15, height: 24 / 15);
  static const bodyStrong = TextStyle(fontFamily: sans, fontSize: 15, height: 24 / 15, fontWeight: FontWeight.w700);
  static const bodySm = TextStyle(fontFamily: sans, fontSize: 13, height: 20 / 13);
  static const label = TextStyle(fontFamily: sans, fontSize: 12, height: 16 / 12, fontWeight: FontWeight.w700);
}
