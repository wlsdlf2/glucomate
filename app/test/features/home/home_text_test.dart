import 'package:flutter_test/flutter_test.dart';
import 'package:glucomate/features/home/home_text.dart';

void main() {
  test('홈 날짜 제목은 "요일, 월 일"', () {
    expect(homeDateLabel(DateTime(2026, 12, 16)), '수요일, 12월 16일');
    expect(homeDateLabel(DateTime(2026, 12, 20)), '일요일, 12월 20일');
  });

  group('말랑이 말풍선', () {
    test('아침(5~10시)에 공복 혈당을 아직 안 적었으면 공복 혈당을 권한다', () {
      expect(
        mallangLine(DateTime(2026, 12, 16, 7), fastingDone: false),
        '좋은 아침!\n공복 혈당부터 적어 볼까?',
      );
    });

    test('아침이어도 공복 혈당을 적었으면 평소 인사', () {
      expect(
        mallangLine(DateTime(2026, 12, 16, 7), fastingDone: true),
        '오늘도 같이\n기록해 보자!',
      );
    });

    test('점심때(11~14시)는 점심 기록을 권한다', () {
      expect(
        mallangLine(DateTime(2026, 12, 16, 11), fastingDone: true),
        '점심 먹었어?\n한 줄만 적어줘!',
      );
      expect(
        mallangLine(DateTime(2026, 12, 16, 14, 59), fastingDone: false),
        '점심 먹었어?\n한 줄만 적어줘!',
      );
    });

    test('저녁때(17~20시)는 저녁 기록을 권한다', () {
      expect(
        mallangLine(DateTime(2026, 12, 16, 17), fastingDone: true),
        '저녁 먹었어?\n한 줄만 적어줘!',
      );
    });

    test('밤(21시~새벽 4시)에는 쉬자고 한다', () {
      expect(
        mallangLine(DateTime(2026, 12, 16, 21), fastingDone: true),
        '오늘도 수고했어!\n푹 쉬자',
      );
      expect(
        mallangLine(DateTime(2026, 12, 16, 4, 59), fastingDone: false),
        '오늘도 수고했어!\n푹 쉬자',
      );
    });

    test('그 밖의 시간은 평소 인사', () {
      expect(
        mallangLine(DateTime(2026, 12, 16, 15), fastingDone: false),
        '오늘도 같이\n기록해 보자!',
      );
    });
  });
}
