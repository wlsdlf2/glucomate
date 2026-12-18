import 'package:flutter_riverpod/flutter_riverpod.dart';

/// 지금 시각. 테스트에서 고정한다
final clockProvider = Provider<DateTime Function()>((ref) => DateTime.now);

/// 서버의 UTC 시각을 화면에 보일 시각으로. 기기 타임존 = 프로필 타임존(앱 시작 때 맞춤)이라 기기 시각을 쓴다
final localTimeProvider = Provider<DateTime Function(DateTime)>(
  (ref) =>
      (utc) => utc.toLocal(),
);

/// 날짜만 (시 · 분 버림)
DateTime dateOnly(DateTime time) => DateTime(time.year, time.month, time.day);
